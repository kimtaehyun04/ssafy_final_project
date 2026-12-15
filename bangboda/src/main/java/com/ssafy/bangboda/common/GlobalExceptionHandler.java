package com.ssafy.bangboda.common;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.ssafy.bangboda.dto.ErrorResponse;

@RestControllerAdvice	// 모든 창구에서 터진 에러를 여기서 한꺼번에 받아 처리
public class GlobalExceptionHandler {

	// AuthException이 터지면 -> 401 + {code, message}
	@ExceptionHandler(AuthException.class)
	public ResponseEntity<ErrorResponse> handleAuth(AuthException e){
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)  // 401
				.body(new ErrorResponse(e.getCode(), e.getMessage()));
	}
}
