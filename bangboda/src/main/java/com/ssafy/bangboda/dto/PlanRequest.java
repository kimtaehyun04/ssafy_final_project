package com.ssafy.bangboda.dto;

import java.time.LocalDate;

public record PlanRequest(
		String name,
		Boolean withPet,
		LocalDate moveInDate,                   // "2027-03-01" → 날짜로 자동 변환
		RequiredConditions requiredConditions,  // 안쪽 JSON도 상자로 자동 변환
		Weights weights) {
}