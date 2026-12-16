package com.ssafy.bangboda.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record PlanResponse(
		Long id,
		String name,
		boolean withPet,
		LocalDate moveInDate,
		RequiredConditions requiredConditions,
		Weights weights,
		LocalDateTime createdAt) { // JSON에선 "2026-12-15T14:30:00"
}