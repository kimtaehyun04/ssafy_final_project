package com.ssafy.bangboda.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.IdResponse;
import com.ssafy.bangboda.dto.PlanHouseRankingResponse;
import com.ssafy.bangboda.dto.PageResponse;
import com.ssafy.bangboda.dto.PlanRequest;
import com.ssafy.bangboda.dto.PlanResponse;
import com.ssafy.bangboda.dto.PlanSummaryResponse;
import com.ssafy.bangboda.dto.SaveHouseRequest;
import com.ssafy.bangboda.dto.SaveHouseResponse;
import com.ssafy.bangboda.service.PlanService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/plans") // 이 창구 주소 앞부분
@RequiredArgsConstructor
public class PlanController {

	private final PlanService planService;

	// #9 GET /api/plans : 내 플랜 목록 → 200 [ ... ]
	@GetMapping
	public ResponseEntity<List<PlanSummaryResponse>> getMyPlans(@AuthenticationPrincipal Long memberId) {
		return ResponseEntity.ok(planService.getMyPlans(memberId));
	}

	// #10 POST /api/plans : 플랜 만들기 → 201 { "id": 3 }
	@PostMapping
	public ResponseEntity<IdResponse> create(@AuthenticationPrincipal Long memberId, // 토큰에서 누가
			@RequestBody PlanRequest request) { // Body JSON → 주문서
		Long id = planService.create(memberId, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(new IdResponse(id)); // 201 = 새로 만들어짐
	}

	// #11 GET /api/plans/{planId} : 플랜 하나 보기 → 200
	@GetMapping("/{planId}")
	public ResponseEntity<PlanResponse> getPlan(@AuthenticationPrincipal Long memberId,
			@PathVariable Long planId) { // 주소의 {planId} 자리 숫자를 꺼내 줌 (/api/plans/3 → 3)
		return ResponseEntity.ok(planService.getPlan(memberId, planId));
	}

	// #12 PUT /api/plans/{planId} : 플랜 수정 → 200 { "id": 3 }
	@PutMapping("/{planId}")
	public ResponseEntity<IdResponse> update(@AuthenticationPrincipal Long memberId,
			@PathVariable Long planId, @RequestBody PlanRequest request) {
		planService.update(memberId, planId, request);
		return ResponseEntity.ok(new IdResponse(planId));
	}

	// #13 DELETE /api/plans/{planId} : 플랜 삭제 → 204 (돌려줄 내용 없음)
	@DeleteMapping("/{planId}")
	public ResponseEntity<Void> delete(@AuthenticationPrincipal Long memberId, @PathVariable Long planId) {
		planService.delete(memberId, planId);
		return ResponseEntity.noContent().build();
	}

    // #14 GET /api/plans/{planId}/houses
    @GetMapping("/{planId}/houses")
    public PlanHouseRankingResponse getHouseRankings(
            @AuthenticationPrincipal Long memberId,
            @PathVariable("planId") Long planId,
            @RequestParam(name = "sort", defaultValue = "RECOMMEND") String sort
    ) {
        return planService.getHouseRankings(memberId, planId, sort);
    }

	// #16 POST /api/plans/{planId}/houses : 담기 → 201 { planHouseId, label }
	@PostMapping("/{planId}/houses")
	public ResponseEntity<SaveHouseResponse> saveHouse(@AuthenticationPrincipal Long memberId,
			@PathVariable Long planId, @RequestBody SaveHouseRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(planService.saveHouse(memberId, planId, request.houseId()));
	}

	// #17 DELETE /api/plans/{planId}/houses/{houseId} : 빼기 → 204
	@DeleteMapping("/{planId}/houses/{houseId}")
	public ResponseEntity<Void> removeHouse(@AuthenticationPrincipal Long memberId,
			@PathVariable Long planId, @PathVariable Long houseId) {
		planService.removeHouse(memberId, planId, houseId);
		return ResponseEntity.noContent().build();
	}

	// #15 GET /api/plans/{planId}/matching-houses?sort=RENT&page=1&size=10 : 플랜 조건에 맞는 매물
	@GetMapping("/{planId}/matching-houses")
	public ResponseEntity<PageResponse<HouseItem>> getMatchingHouses(@AuthenticationPrincipal Long memberId,
			@PathVariable Long planId,
			@RequestParam(defaultValue = "RENT") String sort, // 안 보내면 기본값
			@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok(planService.getMatchingHouses(memberId, planId, sort, page, size));
	}
}
