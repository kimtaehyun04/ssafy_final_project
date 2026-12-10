package com.ssafy.bangboda.controller;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


import com.ssafy.bangboda.dto.LoginRequest;
import com.ssafy.bangboda.dto.LoginResponse;
import com.ssafy.bangboda.dto.LoginResult;
import com.ssafy.bangboda.security.JwtProvider;
import com.ssafy.bangboda.service.AuthService;

import lombok.RequiredArgsConstructor;

@RestController		// 창구로 등록, 돌려주는 값을 자동으로 JSON으로 바꿔 줌
@RequestMapping("/api/auth")		// 이 창구 주소의 앞부분(아래 주소 앞에 다 붙음)
@RequiredArgsConstructor		// final 필드 받는 생성자 자동 생성
public class AuthController {
	
	private final AuthService authService;	// 매니저 (이름표 타입 -> 스프링이 Impl을 꽂아 줌)
	private final JwtProvider jwtProvider;	// 쿠키 유효시간(14일) 꺼내려고
	
	// POST / api / auth/google (/api/auth + google)
	@PostMapping("/google")
	public ResponseEntity<LoginResponse> loginWithGoogle(@RequestBody LoginRequest request){
		// @RequestBody : 손님이 보낸 JSON { "idToken": "...."} -> LoginRequest 상자로 자동 변환
		
		// 매니저에게 일 시키기(record라 request.idToken() 처럼 괄호로 꺼냄)
		LoginResult result = authService.loginWithGoogle(request.idToken());
		
		// 쿠폰을 쿠키에 담기 (유효기간 =14일)
		ResponseCookie cookie = refreshCookie(result.refreshToken(),
				Duration.ofMillis(jwtProvider.getRefreshMs()));	
		
		return ResponseEntity.ok()	// 200 OK
				.header(HttpHeaders.SET_COOKIE, cookie.toString())	// 쿠폰 -> 쿠키로
				.body(result.body());	// 팔찌 + 회원 정보 -> JSON으로
	}
	
	// 쿠키 만드는 도우미 (재발급, 로그아웃에서도 재사용)
	private ResponseCookie refreshCookie(String value, Duration maxAge) {
		return ResponseCookie.from("refreshToken", value) // 쿠키 이름 = refreshToken
			.httpOnly(true)	// 자바스트립트가 못 읽음 -> 해킹 코드가 못 훔침
			.secure(true)   // https(또는 localhost)에서만 보냄
			.sameSite("Strict") // 다른 사이트에서 온 요청엔 안 붙임
			.path("/api/auth")  // api/auth/... 요청에만 
			.maxAge(maxAge) // 유효기간
			.build();
	}
	
	
	
	
}
