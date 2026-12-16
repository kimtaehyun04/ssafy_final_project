package com.ssafy.bangboda.dto;

// 값이 null이면 "상관없음" → 그래서 int가 아니라 Integer (null 담을 수 있음)
public record RequiredConditions(
		String region,      // "역삼동"
		Integer depositMax, // 보증금 최대 (만원)
		Integer rentMax,    // 월세 최대 (만원)
		Integer areaMin) {  // 최소 면적 (㎡)
}