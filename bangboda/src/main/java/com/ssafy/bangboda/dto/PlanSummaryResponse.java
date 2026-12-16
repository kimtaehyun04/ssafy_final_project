package com.ssafy.bangboda.dto;

public record PlanSummaryResponse(
		Long id,
		String name,
		boolean withPet,
		String summary,     // "보증금 1000 이하 · 월세 70 이하 · 3월 입주 예정"
		int houseCount,
		int visitedCount,
		int analyzedCount,
		Object top,         // 1위 매물: 추천(#14) 생기면 채움, 지금은 null
		Object nextTodo) {  // 다음 방문: 나중에 채움, 지금은 null
}