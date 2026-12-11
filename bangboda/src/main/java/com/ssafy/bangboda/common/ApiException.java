package com.ssafy.bangboda.common;



import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class ApiException extends RuntimeException {
	
	private final HttpStatus status; // 몇 번 에러로 보낼지 (400, 403, 404, 409 ...)
	private final String code;		// 명세 에러 코드 (예 : INVALID_NICKNAME)
	
	public ApiException(HttpStatus status, String code, String message) {
		super(message);	// message는 부모(RuntimeException)에 맡김 -> getMessage()로 꺼냄
		this.status = status;
		this.code = code;
	}
}
