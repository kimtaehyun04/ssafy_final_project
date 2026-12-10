package com.ssafy.bangboda.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

import com.ssafy.bangboda.common.AuthException;  

@Component
public class GoogleTokenVerifier {
	
	private final GoogleIdTokenVerifier verifier;
	
	public GoogleTokenVerifier(@Value("${google.client-id}") String clientId) {
		this.verifier = new GoogleIdTokenVerifier.Builder(
				new NetHttpTransport(), 	// 구글 공개키 받아 올 인터넷 도구
				GsonFactory.getDefaultInstance()) 	// JSON 읽는 도구
				.setAudience(List.of(clientId))	// "우리 앱 번호는 이거야" -> aud 대조에 씀
				.build();
	}
	
	// 통과 -> 증명서 내용(구글 회원번호 sub, 이메일)을 돌려줌
	// 실패 -> AuthException(UNAUTHORIZED) 던짐 -> 401
	public GoogleIdToken.Payload verify(String idToken){
		GoogleIdToken token;
		try {
			token = verifier.verify(idToken);	// 도장,만료,발급자,aud 4가지 한번에 검사
		}	catch (Exception e) {
			// 글자가 꺠졌거나, 구글 서버 접속 실패 등
			throw new AuthException("UNAUTHORIZED", "Google 토큰을 확인할 수 없어요.");
		}
		if(token == null) {
			// 검사는 했는데 불합격(가짜, 만료, 다른 앱용)
			throw new AuthException("UNAUTHORIZED", "유효하지 않은 Google 토큰이에요.");
		}
		return token.getPayload();	// 내용물 : getSubject()=구글 회원번호, getEmail()=이메일
	}
}
