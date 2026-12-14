package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.MemberResponse;

public interface MemberService {
	MemberResponse getMe(Long memberId); // 내 정보

	MemberResponse updateNickname(Long memberId, String nickname);

	// 닉네임 저장 -> 바뀐 내 정보
	void withdraw(Long memberId); // 회원 탈퇴 (돌려줄 것 없음)
}
