package com.ssafy.bangboda.dto;

public record Weights(
		Integer cost,      // 비용
		Integer transit,   // 교통
		Integer noise,     // 방음
		Integer light,     // 채광
		Integer facility) { // 시설
}