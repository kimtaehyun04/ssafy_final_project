package com.ssafy.bangboda.common;

import lombok.Getter;

@Getter
public class AuthException extends RuntimeException {
	// 에러 이름표. 프론트가 이걸 보고 행동을 정함
	// UNAUTHORIZED → 로그인 필요
	// TOKEN_EXPIRED → 재발급 시도
	// INVALID_REFRESH_TOKEN → 다시 로그인
	private final String code;

	public AuthException(String code, String message) {
		super(message); // 사람이 읽을 설명 (부모 RuntimeException에 맡김)
		this.code = code;
	}
}
