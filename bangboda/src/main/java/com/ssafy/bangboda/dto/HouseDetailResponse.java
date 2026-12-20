package com.ssafy.bangboda.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// #7 매물 상세
public record HouseDetailResponse(
		Long id,
		String title,
		String region,
		String dong,
		String jibun,
		String housingType,
		String buildingName,
		Long deposit,        // 만원
		Long monthlyRent,    // 만원
		BigDecimal area,
		Integer floor,
		Integer buildYear,
		LocalDate contractDate,
		String contractTerm,
		BigDecimal lat,
		BigDecimal lng,
		Station station,
		Source source,             // 데이터 출처 (WBS 8.3)
		List<String> checkOnSite,  // 실거래 데이터에 없어서 현장에서 볼 것
		int reviewCount,
		PlanMatch planMatch) {     // 로그인 + ?planId 있을 때만, 아니면 null

	// 출처: { "label": "국토교통부 전월세 실거래가", "usedInScore": true, "contractMonth": "2026-11" }
	public record Source(String label, boolean usedInScore, String contractMonth) {
	}

	// 플랜 조건과 맞는지
	public record PlanMatch(Long planId, String planName, int total, int matched, int unchecked,
			List<MatchItem> items, boolean saved, Long planHouseId) {
	}

	// 조건 1개 결과: { "condition": "AREA", "result": "UNCHECKED", "reason": "면적 정보 없음" }
	public record MatchItem(String condition, String result, String reason) {
	}
}
