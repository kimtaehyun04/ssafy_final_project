package com.ssafy.bangboda.security;

import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component
public class JwtProvider {

	private final SecretKey key; // 도장
	private final long accessMs; // Access 팔찌 시간 (밀리초)
	private final long refreshMs; // Refresh 쿠폰 시간(밀리초)

	public JwtProvider(@Value("${jwt.secret}") String secret, 
			@Value("${jwt.access-minutes}") long accessMinutes,
			@Value("${jwt.refresh-days}") long refreshDays) {
		this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)); // 글자 -> 도장
		this.accessMs = accessMinutes * 60 * 1000; // 30분 -> 밀리초
		this.refreshMs = refreshDays * 24 * 60 * 60 * 1000; // 14일 -> 밀리초
	}

	public String createAccessToken(Long memberId) {
		return create(memberId, "access", accessMs);
	}

	public String createRefreshToken(Long memberId) {
		return create(memberId, "refresh", refreshMs);
	}

	private String create(Long memberId, String type, long validMs) {
		Date now = new Date();
		return Jwts.builder().subject(String.valueOf(memberId)) // 몇번 회원 팔찌인지
				.claim("type", type) // 팔찌인지 쿠폰인지
				.id(UUID.randomUUID().toString()) // 팔찌마다 고유변호
				.issuedAt(now) // 만든 시각
				.expiration(new Date(now.getTime() + validMs)) // 끝나는 시각
				.signWith(key) // 도장 쾅
				.compact(); // 문자열 한 줄로 완성
	}

	// 도장이 가짜거나 시간 지났으면 여기서 에러가 터짐 -> 4번 필터에서 잡아서 401
	public Claims parse(String token) {
		return Jwts.parser().verifyWith(key) // 우리 도장으로 대조
				.build().parseSignedClaims(token).getPayload(); // 통과하면 팔찌에 적힌 내용을 돌려줌
	}

	public Long getMemberId(Claims claims) { // 팔찌에서 회원 번호 꺼내기
		return Long.valueOf(claims.getSubject());
	}

	public String getType(Claims claims) { // 팔찌에서 access/refresh 꺼내기
		return claims.get("type", String.class);
	}
	
	public long getRefreshMs() {   // 쿠폰 유효시간 알려 주기 (장부에 끝나는 시각 적을 때 씀)
		return refreshMs;
	}
}
