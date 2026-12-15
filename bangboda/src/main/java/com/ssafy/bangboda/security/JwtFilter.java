
package com.ssafy.bangboda.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {	// 요청 1번에 딱 1번만 실행되는 문지기
	
	private final JwtProvider jwtProvider;	// 팔찌 검사기
	
	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException{
		
		String header = request.getHeader("Authorization");	//	"Bearer eyJ..." 꺼내기
		
		if(header != null && header.startsWith("Bearer ")) {	// 팔찌를 보여 준 경우만 검사
			String token = header.substring(7);  // 앞의 "Bearer" 7글자 떼기
			try {
				Claims claims = jwtProvider.parse(token);	// 도장, 시간 검사	
				if("access".equals(jwtProvider.getType(claims))) {	// 쿠폰(refresh)은 팔찌로 안 받아줌
					Long memberId = jwtProvider.getMemberId(claims);
					// 꼬리표: (누구 = 회원번호, 비밀번호 = 없음, 권한 = 없음)
					UsernamePasswordAuthenticationToken auth = 
							new UsernamePasswordAuthenticationToken(memberId, null, List.of());
					SecurityContextHolder.getContext().setAuthentication(auth); // 꼬리표 붙이기
				}
			} catch (ExpiredJwtException e) {
				request.setAttribute("authError", "TOKEN_EXPIRED"); // 만료 -> 안내원에게 메모
			} catch (JwtException | IllegalArgumentException e) {
				request.setAttribute("authError", "UNAUTHORIZED"); // 가짜, 깨짐
			}
		}
		chain.doFilter(request, response); // 다음 단계로 (막을지는 SecurityConfig 규칙이 정함)
	}
}
