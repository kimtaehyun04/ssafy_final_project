package com.ssafy.bangboda.dao;

import org.apache.ibatis.annotations.Mapper;
import com.ssafy.bangboda.model.RefreshToken;

@Mapper
public interface RefreshTokenDao {
	int insert(RefreshToken token);                 // 새 쿠폰 적기 (로그인·재발급)
	RefreshToken findByTokenHash(String tokenHash); // 지문으로 쿠폰 찾기 (재발급)
	int deleteById(Long id);                        // 쿠폰 한 장 지우기 (회전: 헌 쿠폰 폐기)
	int deleteByTokenHash(String tokenHash);        // 지문으로 지우기 (로그아웃)
	int deleteByMemberId(Long memberId);            // 그 회원 쿠폰 전부 지우기 (도둑 감지)
}