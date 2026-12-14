package com.ssafy.bangboda.client;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

@Component // 스프링이 이 클래스를 하나 만들어 두고, 필요한 곳에 넣어 줌
public class MolitRentClient {

	private static final int PAGE_SIZE = 1000; // 한 번에 1000건씩 받기
	private static final String BASE = "https://apis.data.go.kr/1613000/"; // 국토부 API 공통 앞부분

	private final RestClient client; // HTTP 요청 보내는 도구 (주소창 역할)
	private final String serviceKey; // 국토부 키

	// ${molit.service-key:} 끝의 ':' = 값이 없으면 빈 문자열. 태현님 PC(키 파일 없음)에서도 서버가 켜지게
	public MolitRentClient(@Value("${molit.service-key:}") String serviceKey) {
		this.client = RestClient.create(); // 기본 설정 RestClient 하나 직접 만들기
		this.serviceKey = serviceKey;
	}

	// 거래 한 건을 담는 상자. {} 로 바로 닫음 (안에 아무것도 안 넣음)
	public record RentDeal(String housingType, String sggCode, String dong, String jibun, String buildingName,
			String area, String floor, String buildYear, String deposit, String monthlyRent, String dealYear,
			String dealMonth, String dealDay, String contractTerm) {}

	// 예: fetch("ROW_HOUSE", "11680", "202611") → 강남구 2026년 11월 연립다세대 거래 전부
	public List<RentDeal> fetch(String housingType, String sggCode, String yearMonth) {
		// 유형마다 API 주소 뒷부분이 달라서 골라 줌
		String api = switch (housingType) {
			case "ROW_HOUSE" -> "RTMSDataSvcRHRent/getRTMSDataSvcRHRent";     // 연립다세대
			case "MULTI_HOUSE" -> "RTMSDataSvcSHRent/getRTMSDataSvcSHRent";   // 단독다가구
			case "OFFICETEL" -> "RTMSDataSvcOffiRent/getRTMSDataSvcOffiRent"; // 오피스텔
			default -> throw new IllegalArgumentException(housingType);
		};

		List<RentDeal> deals = new ArrayList<>(); // 결과 모을 바구니
		int pageNo = 1;
		while (true) {
			// 아까 주소창에 넣은 주소랑 똑같이 조립
			String url = BASE + api + "?serviceKey=" + serviceKey
					+ "&LAWD_CD=" + sggCode + "&DEAL_YMD=" + yearMonth
					+ "&pageNo=" + pageNo + "&numOfRows=" + PAGE_SIZE;

			// URI.create: 주소를 "이미 완성된 것"으로 취급해서 스프링이 다시 건드리지 않게 함
			byte[] xml = client.get().uri(URI.create(url)).retrieve().body(byte[].class);

			int count = parse(xml, housingType, sggCode, deals); // XML 읽어서 바구니에 담고, 몇 건이었는지 받기
			if (count < PAGE_SIZE) break; // 1000건보다 적으면 마지막 페이지 → 끝
			pageNo++;                      // 꽉 찼으면 다음 페이지
		}
		return deals;
	}

	// XML 글자 → <item> 하나마다 RentDeal 하나로 바꿔서 deals에 넣음. 돌려주는 값 = item 개수
	private int parse(byte[] xml, String housingType, String sggCode, List<RentDeal> deals) {
		try {
			// 자바에 원래 들어 있는 XML 읽는 도구. 트리 구조로 만들어 줌
			Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
					.parse(new ByteArrayInputStream(xml));
			NodeList items = doc.getElementsByTagName("item"); // <item> 전부 찾기

			for (int i = 0; i < items.getLength(); i++) {
				Element item = (Element) items.item(i);
				deals.add(new RentDeal(
						housingType, sggCode,
						text(item, "umdNm"),        // 법정동 "역삼동"
						text(item, "jibun"),        // 지번 (단독다가구엔 없음 → null)
						firstNonNull(text(item, "mhouseNm"), text(item, "offiNm")),        // 건물명
						firstNonNull(text(item, "excluUseAr"), text(item, "totalFloorAr")), // 면적
						text(item, "floor"),
						text(item, "buildYear"),
						text(item, "deposit"),      // "1,000" (만원, 쉼표 있음)
						text(item, "monthlyRent"),
						text(item, "dealYear"),
						text(item, "dealMonth"),
						text(item, "dealDay"),
						text(item, "contractTerm")));
			}
			return items.getLength();
		} catch (Exception e) {
			// 키 오류처럼 XML 모양이 다르면 여기로 옴. 응답 내용을 같이 보여 줌
			throw new IllegalStateException("국토부 응답을 읽지 못함: " + new String(xml, StandardCharsets.UTF_8), e);
		}
	}

	// <tag>값</tag>에서 값 꺼내기. 태그가 없거나 공백뿐이면 null
	private String text(Element item, String tag) {
		NodeList list = item.getElementsByTagName(tag);
		if (list.getLength() == 0) return null;
		String value = list.item(0).getTextContent().trim(); // 앞뒤 공백 제거
		return value.isEmpty() ? null : value;
	}

	// 둘 중 null 아닌 쪽 고르기
	private String firstNonNull(String a, String b) {
		return a != null ? a : b;
	}
}