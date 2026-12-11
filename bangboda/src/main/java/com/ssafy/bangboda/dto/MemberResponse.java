package com.ssafy.bangboda.dto;

import java.time.LocalDate;

// GET·PATCH /api/members/me 응답
public record MemberResponse(
		Long id,
		String nickname,
		String email,            // 가린 이메일 (gi****@gmail.com)
		LocalDate joinedAt,      // 가입일만 (시간 X) → JSON "2026-12-10"
		int planCount,           // 내 플랜 수
		int visitCount,          // 내 방문 기록 수
		int publicReviewCount) { // 공개한 후기 수
}