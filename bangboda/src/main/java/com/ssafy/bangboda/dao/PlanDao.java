package com.ssafy.bangboda.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.bangboda.dto.PlanListRow;
import com.ssafy.bangboda.model.Plan;


@Mapper // MyBatis야, 진짜 동작은 PlanMapper.xml 보고 만들어 줘
public interface PlanDao {
	
	int insert(Plan plan);    // 새 플랜 저장 (저장 후 plan.id에 새 번호가 채워짐)

	Plan findById(Long id);   // 플랜 번호로 한 줄 찾기 (없으면 null)

	int update(Plan plan);    // 플랜 수정 (plan에 id + 바뀐 값 담아서)

	int deleteById(Long id);  // 플랜 삭제 (CASCADE로 담은 매물·방문 기록도 같이)
	
	List<PlanListRow> findListByMemberId(Long memberId); // 내 플랜 목록 + 숫자 3개
}