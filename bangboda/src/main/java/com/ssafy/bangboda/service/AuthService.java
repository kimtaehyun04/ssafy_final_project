package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.LoginResult;

public interface AuthService {
	LoginResult loginWithGoogle(String idToken); 	// 구글 로그인
}
