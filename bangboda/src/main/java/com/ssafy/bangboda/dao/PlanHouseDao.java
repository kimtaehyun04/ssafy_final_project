package com.ssafy.bangboda.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.bangboda.model.PlanHouse;

@Mapper
public interface PlanHouseDao {
	// 값이 2개 이상이면 @Param으로 XML에서 부를 이름을 붙여 줘야 해요 (#{planId}, #{houseId})
	boolean exists(@Param("planId") Long planId, @Param("houseId") Long houseId); // 이미 담았나?

	int insert(PlanHouse planHouse); // 담기 (저장 후 planHouse.id 채워짐)

	int countUpTo(@Param("planId") Long planId, @Param("planHouseId") Long planHouseId); // 몇 번째로 담았나

	int delete(@Param("planId") Long planId, @Param("houseId") Long houseId); // 빼기 (지운 줄 수)

	Long findId(@Param("planId") Long planId, @Param("houseId") Long houseId); // 담기 번호 (안 담았으면 null)
}