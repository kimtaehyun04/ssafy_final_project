package com.ssafy.bangboda.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.bangboda.dto.CountResponse;
import com.ssafy.bangboda.dto.HouseDetailResponse;
import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.HouseSearchCondition;
import com.ssafy.bangboda.dto.PageResponse;
import com.ssafy.bangboda.service.HouseService;
import com.ssafy.bangboda.service.ReviewService;
import com.ssafy.bangboda.dto.HouseReviewsResponse;

import lombok.RequiredArgsConstructor;

// 매물 창구: 로그인 없이도 볼 수 있음 (SecurityConfig에서 GET /api/houses/** permitAll)
@RestController
@RequestMapping("/api/houses")
@RequiredArgsConstructor
public class HouseController {

	private final HouseService houseService;
	private final ReviewService reviewService;

	// #8 공개 후기와 항목별 상충 안내
	@GetMapping("/{houseId}/reviews")
	public HouseReviewsResponse reviews(@PathVariable Long houseId,
			@RequestParam(name = "sort", defaultValue = "LATEST") String sort,
			@AuthenticationPrincipal Long memberId) {
		return reviewService.getHouseReviews(houseId, memberId, sort);
	}

	// #5 GET /api/houses?keyword=역삼&rentMax=70&page=1 : 매물 검색
	// @ModelAttribute = 주소 뒤 ?이름=값 들을 HouseSearchCondition 칸에 이름 맞춰 채워 줌
	@GetMapping
	public ResponseEntity<PageResponse<HouseItem>> search(@ModelAttribute HouseSearchCondition cond) {
		cond.setPlanId(null); // 주소로 planId를 보내도 무시 (담김 정보는 #15에서만)
		return ResponseEntity.ok(houseService.search(cond));
	}

	// #6 GET /api/houses/count : 같은 조건으로 개수만 → { "totalCount": 24 }
	@GetMapping("/count")
	public ResponseEntity<CountResponse> count(@ModelAttribute HouseSearchCondition cond) {
		cond.setPlanId(null);
		return ResponseEntity.ok(new CountResponse(houseService.count(cond)));
	}

	// #7 GET /api/houses/{houseId}?planId=3 : 매물 상세
	// 로그인 안 했으면 memberId = null (팔찌 없이 들어온 손님)
	@GetMapping("/{houseId}")
	public ResponseEntity<HouseDetailResponse> detail(@PathVariable Long houseId,
			@RequestParam(required = false) Long planId, @AuthenticationPrincipal Long memberId) {
		return ResponseEntity.ok(houseService.getDetail(houseId, memberId, planId));
	}
}
