package com.ssafy.bangboda.controller;

import java.time.Duration; // (추가) 쿠키 수명

import org.springframework.http.HttpHeaders; // (추가) Set-Cookie 헤더 이름
import org.springframework.http.ResponseCookie; // (추가) 쿠키 만들기
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping; // (추가) DELETE 요청
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.bangboda.dto.MemberResponse;
import com.ssafy.bangboda.dto.NicknameRequest;
import com.ssafy.bangboda.dto.ReviewVisitListResponse;
import com.ssafy.bangboda.service.MemberService;
import com.ssafy.bangboda.service.ReviewService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members") // 이 창구 주소 앞부분
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService; // 직원(스프링이 MemberServiceImpl을 꽂아 줌)

	private final ReviewService reviewService;

	@GetMapping("/me/visits")
	public ReviewVisitListResponse getReviewVisits(@AuthenticationPrincipal Long memberId,
			@RequestParam(name = "filter", defaultValue = "ALL") String filter) {
		return reviewService.list(memberId, filter);
	}

	// #2 GET /api/members/me : 내 정보
	@GetMapping("/me")
	public ResponseEntity<MemberResponse> getMe(@AuthenticationPrincipal Long memberId) {
		// @AuthenticationPrincipal : JwtFilter가 붙인 이름표에서 회원번호를 꺼내 줌
		return ResponseEntity.ok(memberService.getMe(memberId)); // 200 + JSON
	}

	// #3 PATCH /api/members/me : 닉네임 수정
	@PatchMapping("/me")
	public ResponseEntity<MemberResponse> updateNickname(@AuthenticationPrincipal Long memberId, // 누가
			@RequestBody NicknameRequest request) { // 무엇으로 { "nickname" : "기린"}
		return ResponseEntity.ok(memberService.updateNickname(memberId, request.nickname()));
	}

	// #4 DELETE /api/members/me : 회원 탈퇴
	@DeleteMapping("/me")
	public ResponseEntity<Void> withdraw(@AuthenticationPrincipal Long memberId) {
		memberService.withdraw(memberId); // DB에서 회원 삭제 (CASCADE로 나머지도 같이)

		// 브라우저의 refreshToken 쿠키 지우기: 로그인 때와 같은 이름·경로로 "빈 값 + 수명 0초"
		ResponseCookie cookie = ResponseCookie.from("refreshToken", "").httpOnly(true).secure(true).sameSite("Strict")
				.path("/api/auth") // 로그인 쿠키와 같은 경로여야 지워짐!
				.maxAge(Duration.ZERO) // 수명 0 = 지금 바로 삭제
				.build();

		return ResponseEntity.noContent() // 204 (돌려줄 내용 없음)
				.header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
	}
}
