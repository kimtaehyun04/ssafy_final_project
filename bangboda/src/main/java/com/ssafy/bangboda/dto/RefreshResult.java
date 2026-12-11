package com.ssafy.bangboda.dto;

// 서비스 -> 컨트롤러 전달용 (LoginResult랑 같은 역할)
// body = 손님에게 JSON으로, refreshToken = 쿠키로 보낼 새 쿠폰
public record RefreshResult(TokenResponse body, String refreshToken) {

}
