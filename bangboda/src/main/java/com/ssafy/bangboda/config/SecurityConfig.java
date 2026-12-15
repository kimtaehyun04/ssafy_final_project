package com.ssafy.bangboda.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.ssafy.bangboda.security.JwtAuthenticationEntryPoint;
import com.ssafy.bangboda.security.JwtFilter;
import com.ssafy.bangboda.security.JwtProvider;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor // final 필드 채워 주는 생성자 자동 생성
public class SecurityConfig {

	private final JwtProvider jwtProvider; // 문지기에게 쥐여 줄 팔찌 검사기

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http.formLogin(form -> form.disable()) // 처음 본 로그인 화면 끄기
				.httpBasic(basic -> basic.disable()) // 브라우저 기본 로그인 팝업 끄기
				.csrf(csrf -> csrf.disable()) // 쿠키 세션용 보안 끄기(JWT엔 불필요)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// 서버가 "누가 로그인했는지" 기억 안 함. 매번 출입증으로 확인
				.cors(cors -> cors.configurationSource(corsConfigurationSource()))
				// 다른 주소(Vue)의 요청 허용

				// 규칙표 : 위에서부터 순서대로 확인
				.authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						// 브라우저 CORS 사전 확인
						.requestMatchers("/api/auth/google", "/api/auth/refresh").permitAll()
						// 로그인, 재발급은 팔찌 없이
						.requestMatchers(HttpMethod.GET, "/api/houses/**").permitAll()
						// 매물 구경은 누구나
						.requestMatchers("/error").permitAll()
						// 스프링 에러 페이지
						.anyRequest().authenticated())
				// 나머지는 이름표 필요

				// 이름표 없이 잠긴 문에 오면 -> 안내원이 401 + {code, message}
				.exceptionHandling(e -> e.authenticationEntryPoint(new JwtAuthenticationEntryPoint()))

				// 스프링 기본 검사대보다 앞에 우리 문지기 세우기
				.addFilterBefore(new JwtFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);

		return http.build(); // 다 적은 종이를 규칙표로 완성

	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();

		config.setAllowedOrigins(List.of("http://localhost:5173")); // Vue 주소만 허용
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")); // 허용할 요청 종류
		config.setAllowedHeaders(List.of("*")); // 출입증 헤더 등 전부 허용
		config.setAllowCredentials(true); // 쿠키(Refresh) 주고받기 허용

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);

		return source;
	}

}
