package com.ssafy.bangboda.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.bangboda.dto.MemberResponse;
import com.ssafy.bangboda.dto.NicknameRequest;
import com.ssafy.bangboda.service.MemberService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members")	// 이 창구 주소 앞부분
@RequiredArgsConstructor
public class MemberController {
	
	private final MemberService memberService;	// 직원(스프링이 MemverServiceImpl을 꽂아 줌)
	
	// #2 GET /api/members/me : 내 정보
	@GetMapping("/me")
	public ResponseEntity<MemberResponse> getMe(@AuthenticationPrincipal Long memberId){
		// @@AuthenticationPrincipal : JwtFilter가 붙인 이름표에서 회원번호를 꺼내 줌
		return ResponseEntity.ok(memberService.getMe(memberId)); // 200 + JSON
	}
	
	// #3 PATCH /api/members/me : 닉네임 수정
	@PatchMapping("/me")
	public ResponseEntity<MemberResponse> updateNickname(
		@AuthenticationPrincipal Long memberId,		// 누가
		@RequestBody NicknameRequest request) {		// 무엇으로 { "nickname" : "기린"}
		return ResponseEntity.ok(memberService.updateNickname(memberId, request.nickname()));
	}
	
	
	
	
	
}
