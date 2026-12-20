package com.ssafy.bangboda.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// 매물 목록 카드 1장 (#5 매물 찾기, #15 플랜 조건 매물 둘 다 씀)
public record HouseItem(
		Long id,
		String title,
		String region,
		String housingType,
		String buildingName,
		Long deposit,        // 만원
		Long monthlyRent,    // 만원
		BigDecimal area,
		Integer floor,
		Integer buildYear,
		LocalDate contractDate,
		BigDecimal lat,      // 지도 핀 위치 (없으면 null → 핀 안 그림)
		BigDecimal lng,
		Station station,
		List<String> uncheckedConditions, // 값이 없어 확인 못 한 조건 → "추가 확인 필요"
		int reviewCount,
		Boolean saved,       // #15에서만 true/false, #5에선 null
		Long planHouseId,    // #15에서만
		String label) {      // #15에서만
}
