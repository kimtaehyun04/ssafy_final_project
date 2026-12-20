package com.ssafy.bangboda.service;

import java.util.List;

import com.ssafy.bangboda.dto.PlanHouseRankingResponse;
import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.PageResponse;

import com.ssafy.bangboda.dto.PlanRequest;
import com.ssafy.bangboda.dto.PlanResponse;
import com.ssafy.bangboda.dto.PlanSummaryResponse;
import com.ssafy.bangboda.dto.SaveHouseResponse;

public interface PlanService {
	List<PlanSummaryResponse> getMyPlans(Long memberId);                  // #9 목록

	Long create(Long memberId, PlanRequest request);                      // #10 만들기

	PlanResponse getPlan(Long memberId, Long planId);                     // #11 하나 보기

	void update(Long memberId, Long planId, PlanRequest request);         // #12 수정

	void delete(Long memberId, Long planId);                              // #13 삭제

	SaveHouseResponse saveHouse(Long memberId, Long planId, Long houseId); // #16 담기

	void removeHouse(Long memberId, Long planId, Long houseId);           // #17 빼기

    PlanHouseRankingResponse getHouseRankings(Long memberId, Long planId, String sort);
	// #15 이 플랜 조건에 맞는 매물 (+담겼는지)
	PageResponse<HouseItem> getMatchingHouses(Long memberId, Long planId, String sort, int page, int size);
}
