package com.ssafy.bangboda.serviceImpl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.common.AuthException;
import com.ssafy.bangboda.dao.MemberDao;
import com.ssafy.bangboda.dto.MemberResponse;
import com.ssafy.bangboda.model.Member;
import com.ssafy.bangboda.service.MemberService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

	private final MemberDao memberDao; // 회원 명부 (스프링이 꽂아 줌)

	@Override
	public MemberResponse getMe(Long memberId) {
		Member member = memberDao.findById(memberId); // 팔찌의 회원번호로 명부에서 찾기
		if (member == null) {
			// 팔찌는 진짜인데 명부에 없음 (탈퇴 등) → 다시 로그인
			throw new AuthException("UNAUTHORIZED", "로그인이 필요해요.");
		}
		return toResponse(member); // DB 모양 → 명세 모양
	}

	@Override
	@Transactional
	public MemberResponse updateNickname(Long memberId, String nickname) {
		// 1. 앞뒤 공백 자르기 (null이면 빈 글자로)
		String value = (nickname == null) ? "" : nickname.trim();

		// 2. 검사: 1~30자 아니면 400
		if (value.isEmpty() || value.length() > 30) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NICKNAME", "닉네임은 1~30자로 입력해 주세요.");
		}

		// 3. 저장: Member 상자에 id + 새 닉네임만 담아서 보냄 (XML의 #{id}, #{nickname})
		Member member = new Member();
		member.setId(memberId);
		member.setNickname(value);
		memberDao.updateNickname(member);

		// 4. 명세대로 "바뀐 내 정보"를 돌려줌 → 위에 만든 getMe 재사용
		return getMe(memberId);
	}

	@Override
	@Transactional // 이 안의 DB 작업은 한 묶음: 실패하면 전부 되돌림
	public void withdraw(Long memberId) {
		// member 한 줄 삭제 → CASCADE로 플랜·방문·사진·AI·후기·쿠폰까지 같이 삭제
		int deleted = memberDao.deleteById(memberId);

		// 지워진 줄이 0 = 명부에 이미 없음 (이미 탈퇴함) → 다시 로그인하라고 401
		if (deleted == 0) {
			throw new AuthException("UNAUTHORIZED", "로그인이 필요해요.");
		}
	}

	// Member(DB 한 줄) → MemberResponse(응답 상자)로 옮겨 담기
	private MemberResponse toResponse(Member m) {
		return new MemberResponse(m.getId(), m.getNickname(), // 처음 가입이면 null
				maskEmail(m.getEmail()), // gi****@gmail.com
				m.getCreatedAt() == null ? null : m.getCreatedAt().toLocalDate(), // 날짜+시간 → 날짜만
				memberDao.countPlans(m.getId()), memberDao.countVisits(m.getId()),
				memberDao.countPublicReviews(m.getId()));
	}

	// giga@gmail.com → gi****@gmail.com (AuthServiceImpl에 있는 것과 같은 규칙)
	private String maskEmail(String email) {
		if (email == null)
			return null;
		int at = email.indexOf('@');
		if (at <= 2)
			return email;
		return email.substring(0, 2) + "****" + email.substring(at);
	}
}