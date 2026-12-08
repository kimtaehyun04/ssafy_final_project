package com.ssafy.bangboda.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http.formLogin(form -> form.disable()) // 처음 본 로그인 화면 끄기
				.httpBasic(basic -> basic.disable()) // 브라우저 기본 로그인 팝업 끄기
				.csrf(csrf -> csrf.disable()) // 쿠키 세션용 보안 끄기(JWT엔 불필요)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// 서버가 "누가 로그인했는지" 기억 안 함. 매번 출입증으로 확인
				.cors(cors -> cors.configurationSource(corsConfigurationSource()))
				// 다른 주소(Vue)의 요청 허용
				.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
		// 모든 요청(anyRequest) 통과(permitAll. 나중에 잠글 곳

		return http.build(); // 다 적은 종이를 규칙표로 완성

	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();

		config.setAllowedOrigins(List.of("http://localhost:5173")); // Vue 주소만 허용
		config.setAllowedOrigins(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")); // 허용할 요청 종류
		config.setAllowedHeaders(List.of("*")); // 출입증 헤더 등 전부 허용
		config.setAllowCredentials(true); // 쿠키(Refresh) 주고받기 허용
	
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);

		return source;
	}

}
