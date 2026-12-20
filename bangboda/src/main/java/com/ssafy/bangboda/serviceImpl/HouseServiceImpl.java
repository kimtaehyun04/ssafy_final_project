package com.ssafy.bangboda.serviceImpl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.dao.HouseDao;
import com.ssafy.bangboda.dao.PlanDao;
import com.ssafy.bangboda.dao.PlanHouseDao;
import com.ssafy.bangboda.dto.HouseDetailResponse;
import com.ssafy.bangboda.dto.HouseDetailResponse.MatchItem;
import com.ssafy.bangboda.dto.HouseDetailResponse.PlanMatch;
import com.ssafy.bangboda.dto.HouseDetailResponse.Source;
import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.HouseRow;
import com.ssafy.bangboda.dto.HouseSearchCondition;
import com.ssafy.bangboda.dto.PageResponse;
import com.ssafy.bangboda.dto.RequiredConditions;
import com.ssafy.bangboda.dto.Station;
import com.ssafy.bangboda.model.Plan;
import com.ssafy.bangboda.service.HouseService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper; // Boot 4는 tools.jackson

@Service
@RequiredArgsConstructor
public class HouseServiceImpl implements HouseService {

	private final HouseDao houseDao;
	private final PlanDao planDao;           // #7 planMatch: 플랜 조건 꺼내기
	private final PlanHouseDao planHouseDao; // #7 planMatch: 담았는지 확인
	private final ObjectMapper objectMapper; // 플랜 조건 JSON 글자 → 상자

	// 실거래 데이터에 없는 것 = 방문 때 직접 확인 (명세 #7, 서버 상수)
	private static final List<String> CHECK_ON_SITE = List.of("관리비", "창문 방향", "입주 가능일");
	private static final String SOURCE_LABEL = "국토교통부 전월세 실거래가";

	// #5 매물 검색 (한 쪽 + 전체 개수)
	@Override
	public PageResponse<HouseItem> search(HouseSearchCondition cond) {
		List<HouseRow> rows = houseDao.search(cond);   // 이번 쪽 매물들
		long total = houseDao.count(cond);              // 조건 맞는 전체 개수
		List<HouseItem> items = new ArrayList<>();
		for (HouseRow row : rows) {
			items.add(toItem(row, cond));               // DB 줄 → 카드 모양
		}
		return new PageResponse<>(total, cond.getPage(), cond.getSize(), items);
	}

	// #6 개수만
	@Override
	public long count(HouseSearchCondition cond) {
		return houseDao.count(cond);
	}

	// #7 매물 상세
	@Override
	public HouseDetailResponse getDetail(Long houseId, Long memberId, Long planId) {
		HouseRow h = houseDao.findById(houseId);
		if (h == null) {
			throw new ApiException(HttpStatus.NOT_FOUND, "HOUSE_NOT_FOUND", "매물을 찾을 수 없어요.");
		}

		// 출처: 계약일 2026-11-14 → "2026-11"
		Source source = new Source(SOURCE_LABEL, true, h.getContractDate().toString().substring(0, 7));

		// 로그인했고(memberId) 어느 플랜 기준으로 볼지(planId) 왔을 때만 조건 비교
		PlanMatch planMatch = (memberId != null && planId != null) ? makePlanMatch(h, memberId, planId) : null;

		return new HouseDetailResponse(h.getId(), h.getTitle(), h.getRegion(), h.getDong(), h.getJibun(),
				h.getHousingType(), h.getBuildingName(), toManwon(h.getDeposit()), toManwon(h.getRent()),
				h.getArea(), h.getFloor(), h.getBuildYear(), h.getContractDate(), h.getContractTerm(),
				h.getLatitude(), h.getLongitude(), toStation(h), source, CHECK_ON_SITE, h.getReviewCount(),
				planMatch);
	}

	// 플랜 필수 조건 4개(지역·보증금·월세·면적)와 하나씩 비교. 조건을 안 정한 것(null)은 세지 않음
	private PlanMatch makePlanMatch(HouseRow h, Long memberId, Long planId) {
		Plan plan = planDao.findById(planId);
		if (plan == null) {
			throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "플랜을 찾을 수 없어요.");
		}
		if (!plan.getMemberId().equals(memberId)) { // 남의 플랜 기준으로는 못 봄 (WBS 9.3 권한)
			throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "내 플랜만 볼 수 있어요.");
		}
		RequiredConditions c = objectMapper.readValue(plan.getRequiredConditions(), RequiredConditions.class);

		List<MatchItem> items = new ArrayList<>();
		if (c.region() != null && !c.region().isBlank()) {
			items.add(h.getRegion().contains(c.region()) ? matched("REGION") : notMatched("REGION"));
		}
		if (c.depositMax() != null) {
			items.add(h.getDeposit() <= c.depositMax() * 10000L ? matched("DEPOSIT") : notMatched("DEPOSIT"));
		}
		if (c.rentMax() != null) {
			items.add(h.getRent() <= c.rentMax() * 10000L ? matched("RENT") : notMatched("RENT"));
		}
		if (c.areaMin() != null) {
			if (h.getArea() == null) {
				items.add(new MatchItem("AREA", "UNCHECKED", "면적 정보 없음"));
			} else {
				items.add(h.getArea().compareTo(BigDecimal.valueOf(c.areaMin())) >= 0 ? matched("AREA")
						: notMatched("AREA"));
			}
		}

		// 결과별로 세기
		int matched = 0, unchecked = 0;
		for (MatchItem i : items) {
			if (i.result().equals("MATCHED")) matched++;
			if (i.result().equals("UNCHECKED")) unchecked++;
		}

		Long planHouseId = planHouseDao.findId(planId, h.getId()); // 담았으면 번호, 아니면 null
		return new PlanMatch(planId, plan.getName(), items.size(), matched, unchecked, items,
				planHouseId != null, planHouseId);
	}

	private MatchItem matched(String condition) { return new MatchItem(condition, "MATCHED", null); }
	private MatchItem notMatched(String condition) { return new MatchItem(condition, "NOT_MATCHED", null); }

	// DB 줄 → 목록 카드
	private HouseItem toItem(HouseRow h, HouseSearchCondition cond) {
		// 검색에 쓴 조건인데 값이 없어서 확인 못 한 것 → "추가 확인 필요"
		List<String> unchecked = new ArrayList<>();
		if (Boolean.TRUE.equals(cond.getExcludeLowFloor()) && h.getFloor() == null) unchecked.add("FLOOR");
		if (cond.getWalkMinMax() != null && h.getStationWalkMin() == null) unchecked.add("STATION");
		if (cond.getAreaMin() != null && h.getArea() == null) unchecked.add("AREA");

		// #15(planId 있음)일 때만 담김 정보 채우기
		Boolean saved = null;
		String label = null;
		if (cond.getPlanId() != null) {
			saved = h.getPlanHouseId() != null;
			if (saved) label = String.valueOf((char) ('A' + h.getSavedOrder() - 1)); // 3 → "C"
		}

		return new HouseItem(h.getId(), h.getTitle(), h.getRegion(), h.getHousingType(), h.getBuildingName(),
				toManwon(h.getDeposit()), toManwon(h.getRent()), h.getArea(), h.getFloor(), h.getBuildYear(),
				h.getContractDate(), h.getLatitude(), h.getLongitude(), toStation(h), unchecked,
				h.getReviewCount(), saved, h.getPlanHouseId(), label);
	}

	// 역 정보가 없으면(단독다가구) station 자체를 null
	private Station toStation(HouseRow h) {
		return h.getNearestStation() == null ? null : new Station(h.getNearestStation(), h.getStationWalkMin());
	}

	// 원 → 만원 (DB는 원, API는 만원)
	private Long toManwon(Long won) {
		return won == null ? null : won / 10000;
	}
}
