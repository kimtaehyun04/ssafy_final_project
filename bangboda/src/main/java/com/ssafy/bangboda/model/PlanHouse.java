package com.ssafy.bangboda.model;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlanHouse { // plan_house 테이블 한 줄 = "어느 플랜에 어느 매물을 담았나"
	private Long id;       // 담기 번호 (planHouseId)
	private Long planId;   // 어느 플랜에
	private Long houseId;  // 어느 매물을
	private LocalDateTime createdAt; // 담은 시각
	private LocalDateTime updatedAt;
}