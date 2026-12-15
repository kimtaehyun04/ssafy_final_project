package com.ssafy.bangboda.dto;

// 프론트가 보내는 JSON: { "idToken": "eyJ..." }
public record LoginRequest(String idToken) {
}