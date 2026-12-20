package com.ssafy.bangboda.dto;

import com.ssafy.bangboda.model.House;

import lombok.Getter;
import lombok.Setter;

// DB에서 꺼낸 매물 한 줄 = House 칸 전부 + 같이 센 값들 (extends로 House 칸을 물려받음)
@Getter
@Setter
public class HouseRow extends House {
	private int reviewCount;  // 이 매물 후기 수
	private Long planHouseId; // #15에서만: 이 플랜에 담겼으면 담기 번호, 아니면 null
	private Integer savedOrder; // #15에서만: 몇 번째로 담았나 (3 → "C")
}
