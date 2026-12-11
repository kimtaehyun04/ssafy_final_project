package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.MemberResponse;

public interface MemberService {
	MemberResponse getMe(Long memberId);		// 내 정보
	MemberResponse updateNickname(Long memberId, String nickname);
	// 닉네임 저장 -> 바뀐 내 정보
}
