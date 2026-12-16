package com.ssafy.bangboda.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Plan {
	private Long id;                  // id (플랜 번호)
	private Long memberId;            // member_id (플랜 주인)
	private String name;              // name
	private Boolean withPet;          // with_pet (반려동물 같이 사는지)
	private LocalDate moveInDate;     // move_in_date (입주 예정일, 없을 수 있음)
	private String requiredConditions; // required_conditions (JSON을 글자 그대로)
	private String weights;           // weights (JSON을 글자 그대로)
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}