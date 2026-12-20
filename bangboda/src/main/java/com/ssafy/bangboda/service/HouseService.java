package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.HouseDetailResponse;
import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.HouseSearchCondition;
import com.ssafy.bangboda.dto.PageResponse;

public interface HouseService {
	PageResponse<HouseItem> search(HouseSearchCondition cond);                  // #5 (#15도 재사용)
	long count(HouseSearchCondition cond);                                      // #6
	HouseDetailResponse getDetail(Long houseId, Long memberId, Long planId);    // #7 (memberId·planId는 없을 수 있음)
}
