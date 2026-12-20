package com.ssafy.bangboda.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.bangboda.dto.PlanHouseEvaluationRow;
import com.ssafy.bangboda.model.PlanHouse;

@Mapper
public interface PlanHouseDao {

    boolean exists(
            @Param("planId") Long planId,
            @Param("houseId") Long houseId
    );

    int insert(PlanHouse planHouse);

    int countUpTo(
            @Param("planId") Long planId,
            @Param("planHouseId") Long planHouseId
    );

    int delete(
            @Param("planId") Long planId,
            @Param("houseId") Long houseId
    );

    List<PlanHouseEvaluationRow> findEvaluationRows(
            @Param("planId") Long planId
    );

	Long findId(@Param("planId") Long planId, @Param("houseId") Long houseId); // 담기 번호 (안 담았으면 null)
}