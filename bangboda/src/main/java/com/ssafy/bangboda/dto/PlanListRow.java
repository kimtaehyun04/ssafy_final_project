package com.ssafy.bangboda.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter // MyBatis가 setter로 채워 넣어서 record 말고 class
public class PlanListRow {
	private Long id;
	private String name;
	private Boolean withPet;
	private LocalDate moveInDate;
	private String requiredConditions; // JSON 글자 (요약 문구 만들 때 씀)
	private int houseCount;            // 담은 매물 수
	private int visitedCount;          // 방문한 매물 수
	private int analyzedCount;         // AI 분석 끝난 매물 수
}