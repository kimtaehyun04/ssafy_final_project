package com.ssafy.bangboda.dao;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.bangboda.model.Member;

@Mapper // Mybatis야, 이 인터페이스의 진짜 동작은 XML를 보고 만들어줘.
public interface MemberDao {
	Member findByGoogleSub(String googleSub); // 구글 번호로 회원 찾기
	Member findById(Long id);	// 회원 번호로 찾기
	int insert(Member member);	// 새 회원 저장
}
