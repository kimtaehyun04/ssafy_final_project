package com.ssafy.bangboda.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import com.ssafy.bangboda.dto.HouseRow;
import com.ssafy.bangboda.dto.HouseSearchCondition;
import com.ssafy.bangboda.model.House;

@Mapper // MyBatis야, 진짜 동작은 HouseMapper.xml 보고 만들어 줘
public interface HouseDao {
	int insertIgnore(House house); // 매물 하나 저장. 이미 있는 거래면 조용히 건너뜀 (돌려주는 값: 들어간 줄 수 0 또는 1)
	boolean existsById(Long id); // 그 번호의 매물이 진짜 있나?

	List<HouseRow> search(HouseSearchCondition cond); // #5·#15 조건에 맞는 매물 한 쪽
	long count(HouseSearchCondition cond);            // #5·#6 조건에 맞는 매물 총 개수
	HouseRow findById(Long id);                       // #7 매물 하나 (+후기 수)
}
