package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.LoginResult;
import com.ssafy.bangboda.dto.RefreshResult;

public interface AuthService {
	LoginResult loginWithGoogle(String idToken); 	// 구글 로그인
	
	RefreshResult refresh(String refreshToken); // 쿠폰 내고 새 팔찌 + 새 쿠폰 받기
	void logout(String refreshToken);	// 쿠폰 페기 (돌려줄 것 없음)
}
