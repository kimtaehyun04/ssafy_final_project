package com.ssafy.bangboda.security;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 잠긴 주소에 꼬리표 없이 오면 여기서 401 + { code, message}
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException{
		
		String code = (String) request.getAttribute("authError");	// 문지기가 님긴 메모
		if (code == null) code = "UNAUTHORIZED";	// 메모 없음 = 팔찌를 안 가져옴
		
		String message = "TOKEN_EXPIRED".equals(code)
				? "로그인 시간이 지났어요. 다시 시도해 주세요."
				: "로그인이 필요해요.";
		
		response.setStatus(401);
		response.setContentType("application/json;charset=UTF-8");
		response.getWriter().write("{\"code\":\""+ code + "\",\"message\":\"" + message + "\"}");
	}

}
