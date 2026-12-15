package com.ssafy.bangboda.dto;

// 명세 에러 형식 : { "code" : "UNAUTHORIZED", "message": "..."}
public record ErrorResponse(String code, String message) {

}
