package com.ssafy.bangboda.batch;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

import com.ssafy.bangboda.client.KakaoLocalClient;
import com.ssafy.bangboda.client.KakaoLocalClient.Place;
import com.ssafy.bangboda.client.MolitRentClient.RentDeal;
import com.ssafy.bangboda.model.House;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor // final 필드(kakao)를 받는 생성자 자동 생성 → 스프링이 KakaoLocalClient를 넣어 줌
// ItemProcessor<RentDeal, House> = "RentDeal을 받아서 House를 돌려주는 변환기"라는 Spring Batch 약속
public class HouseItemProcessor implements ItemProcessor<RentDeal, House> {

	private final KakaoLocalClient kakao;

	// 같은 주소(같은 건물)를 카카오에 또 묻지 않으려고 기억해 두는 메모장
	// key: 주소, value: [0]=주소 검색 결과, [1]=가까운 역 결과
	private final Map<String, Place[]> cache = new HashMap<>();

	@Override
	public House process(RentDeal d) throws Exception { // 거래 한 건마다 Batch가 이 메서드를 불러 줌
		House h = new House();

		// ---- 1. 그대로 옮기는 값 ----
		h.setHousingType(d.housingType());
		h.setSggCode(d.sggCode());
		h.setDong(d.dong());
		h.setRegion("강남구 " + d.dong());      // 검색용 "강남구 역삼동" (지금은 강남구만 받으니 구 이름을 붙여 줌)
		h.setJibun(d.jibun());
		h.setBuildingName(d.buildingName());
		// 화면 표시 이름: 건물명 있으면 건물명, 없으면 "역삼동 단독다가구" (ERD 규칙)
		h.setTitle(d.buildingName() != null ? d.buildingName() : d.dong() + " " + typeName(d.housingType()));
		h.setContractTerm(d.contractTerm());

		// ---- 2. 글자 → 숫자/날짜로 바꾸는 값 ----
		h.setDeposit(toWon(d.deposit()));       // "1,000"(만원) → 10000000(원)
		h.setRent(toWon(d.monthlyRent()));      // "64" → 640000, 전세면 "0" → 0
		h.setArea(d.area() == null ? null : new BigDecimal(d.area()));                 // "28.89" → 28.89
		h.setFloor(d.floor() == null ? null : Integer.valueOf(d.floor()));            // "-1" → -1 (지하)
		h.setBuildYear(d.buildYear() == null ? null : Integer.valueOf(d.buildYear()));
		h.setContractDate(LocalDate.of(                                               // 2026, 11, 13 → 2026-11-13
				Integer.parseInt(d.dealYear()), Integer.parseInt(d.dealMonth()), Integer.parseInt(d.dealDay())));

		// ---- 3. 중복 방지 지문 ----
		// record의 toString()은 "RentDeal[housingType=..., dong=..., ...]"처럼 모든 값을 이어 붙인 글자
		// → SHA-256으로 64자리 지문을 만듦. 같은 거래면 항상 같은 지문 → DB UNIQUE가 두 번째를 막음
		h.setSourceKey(sha256(d.toString()));

		// ---- 4. 카카오: 좌표 + 가까운 역 (지번이 있을 때만. 단독다가구는 지번이 없어서 건너뜀) ----
		if (d.jibun() != null) {
			String address = "서울 " + h.getRegion() + " " + d.jibun(); // "서울 강남구 역삼동 736-12"

			// computeIfAbsent: 메모장에 이 주소가 있으면 그걸 쓰고, 없을 때만 { } 안을 실행해서 결과를 적어 둠
			Place[] found = cache.computeIfAbsent(address, a -> {
				Place spot = kakao.findAddress(a);                                           // 주소 → 좌표
				Place station = spot == null ? null : kakao.findNearestStation(spot.x(), spot.y()); // 좌표 → 역
				return new Place[] { spot, station };
			});

			if (found[0] != null) {                              // 좌표를 찾았으면
				h.setLongitude(new BigDecimal(found[0].x()));    // x = 경도
				h.setLatitude(new BigDecimal(found[0].y()));     // y = 위도
			}
			if (found[1] != null) {                              // 2km 안에 역이 있으면
				h.setNearestStation(found[1].place_name());      // "역삼역 2호선"
				// 도보 분 = 직선거리 ÷ 67m(1분에 걷는 거리), 올림 (ERD 규칙). 350m → 5.2 → 6분
				h.setStationWalkMin((int) Math.ceil(Integer.parseInt(found[1].distance()) / 67.0));
			}
		}
		return h; // 이 House가 Writer로 넘어가서 DB에 저장됨
	}

	// "1,000" → 쉼표 빼고 → 1000 → ×10000 → 10000000원. 값이 없으면 0
	private Long toWon(String manwon) {
		return manwon == null ? 0L : Long.parseLong(manwon.replace(",", "")) * 10000;
	}

	private String typeName(String type) {
		return switch (type) {
			case "ROW_HOUSE" -> "연립다세대";
			case "MULTI_HOUSE" -> "단독다가구";
			default -> "오피스텔";
		};
	}

	// 글자 → SHA-256 해시 → 64자리 16진수 글자 (source_key가 CHAR(64)인 이유)
	private String sha256(String text) throws Exception {
		byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
		return HexFormat.of().formatHex(hash);
	}
}