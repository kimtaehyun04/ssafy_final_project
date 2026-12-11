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
	
	// ApiException이 터지면 → 그 안에 담긴 상태 코드 + {code, message}
	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ErrorResponse> handleApi(ApiException e) {
		return ResponseEntity.status(e.getStatus())   // 에러가 들고 온 번호 그대로 (400 등)
				.body(new ErrorResponse(e.getCode(), e.getMessage()));
	}
	
}
