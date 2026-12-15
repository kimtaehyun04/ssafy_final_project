package com.ssafy.bangboda.dto;

// body = 프론트에 JSON으로 줄 것
//	refreshToken = Controller가 쿠키에 넣을 것 (JSON엔 절대 안 넣음)
public record LoginResult(LoginResponse body, String refreshToken) {
}