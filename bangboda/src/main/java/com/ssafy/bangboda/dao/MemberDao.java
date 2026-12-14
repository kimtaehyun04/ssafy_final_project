package com.ssafy.bangboda.dao;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.bangboda.model.Member;

@Mapper // Mybatis야, 이 인터페이스의 진짜 동작은 XML를 보고 만들어줘.
public interface MemberDao {
	Member findByGoogleSub(String googleSub); // 구글 번호로 회원 찾기

	Member findById(Long id); // 회원 번호로 찾기

	int insert(Member member); // 새 회원 저장

	int updateNickname(Member member); // 닉네임 바꾸기 (member에 id, nickname 담아서 보냄)

	int countPlans(Long memberId); // 내 플랜 개수

	int countVisits(Long memberId); // 내 방문 기록 개수

	int countPublicReviews(Long memberId); // 내가 공개한 후기 개수

	int deleteById(Long id); // 회원 지우기 (지워진 줄 수를 돌려줌: 1이면 성공, 0이면 이미 없음)
}
