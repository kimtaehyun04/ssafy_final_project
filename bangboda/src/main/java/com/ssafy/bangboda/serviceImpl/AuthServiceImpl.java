package com.ssafy.bangboda.serviceImpl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.ssafy.bangboda.common.AuthException;
import com.ssafy.bangboda.dao.MemberDao;
import com.ssafy.bangboda.dao.RefreshTokenDao;
import com.ssafy.bangboda.dto.LoginResponse;
import com.ssafy.bangboda.dto.LoginResult;
import com.ssafy.bangboda.dto.RefreshResult;
import com.ssafy.bangboda.dto.TokenResponse;
import com.ssafy.bangboda.model.Member;
import com.ssafy.bangboda.model.RefreshToken;
import com.ssafy.bangboda.security.GoogleTokenVerifier;
import com.ssafy.bangboda.security.JwtProvider;
import com.ssafy.bangboda.service.AuthService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;

@Service // 스프링에 "일하는 직원"으로 등록 (Component와 같은데 이름표가 서비스)
@RequiredArgsConstructor // Lombok : final 필드 4개를 받는 생성자를 자동으로 써 줌
public class AuthServiceImpl implements AuthService {

	private final GoogleTokenVerifier googleTokenVerifier; // 구글 검사기
	private final MemberDao memberDao; // 회원 명부
	private final RefreshTokenDao refreshTokenDao; // 쿠폰 장부
	private final JwtProvider jwtProvider; // 팔찌 기계

	@Override // 이름표에 적은 메서드를 여기서 실제로 만든다는 표시
	@Transactional // 아래 DB 일(가입 + 쿠폰 저장)을 한 묶음으로, 중간에 실패하면 전부 취소
	public LoginResult loginWithGoogle(String idToken) {

		// 구글 증명서 확인. 가짜면 여기서 AuthException이 터지고 아래는 실행 안 됨
		GoogleIdToken.Payload payload = googleTokenVerifier.verify(idToken);
		String googleSub = payload.getSubject(); // 구글 회원번호
		String email = payload.getEmail(); // 이메일

		// 명부에서 찾기
		Member member = memberDao.findByGoogleSub(googleSub);
		boolean isNewMember = false; // 일단 "기존 회원"이라고 가정

		if (member == null) { // 명부에 없으면 -> 처음 온 손님
			member = new Member(); // 빈 그릇
			member.setGoogleSub(googleSub);
			member.setEmail(email); // 닉네임은 비워 둠(null)
			memberDao.insert(member); // 저장. 이후 member.getId()에 새 번호가 들어 있음
			isNewMember = true;
		}

		// 팔찌 + 쿠폰 발급 (쿠폰은 장부에도 기록)
		String accessToken = jwtProvider.createAccessToken(member.getId());
		String refreshToken = issueRefreshToken(member.getId());

		// 상자에 담아서 돌려주기
		LoginResponse.MemberInfo info = new LoginResponse.MemberInfo(member.getId(), member.getNickname(),
				maskEmail(member.getEmail()));
		LoginResponse body = new LoginResponse(accessToken, isNewMember, info);
		return new LoginResult(body, refreshToken);
	}
	
	@Override
	@Transactional	// 헌 쿠폰 지우기 + 새 쿠폰 적기를 한 묶음으로 (중간에 실패하면 둘다 취소)
	public RefreshResult refresh(String refreshToken) {
		
		// 1. 쿠키가 아예 없으면 -> 다시 로그인
		if(refreshToken == null) {
			throw new AuthException("INVALID_REFRESH_TOKEN", "다시 로그인해 주세요.");
		}
		
		// 2. 도장, 시간 검사 (가짜거나 14일 지났으면 여기서 걸림)
		Claims claims;
		try {
			claims = jwtProvider.parse(refreshToken);
		} catch (JwtException | IllegalArgumentException e){
			throw new AuthException("INVALID_REFRESH_TOKEN", "다시 로그인해 주세요.");
		}
		
		// 3. 팔찌(access)를 쿠폰인 척 내면 거절
		if(!"refresh".equals(jwtProvider.getType(claims))) {
			throw new AuthException("INVALID_REFRESH_TOKEN", "다시 로그인해 주세요.");
		}
		Long memberId = jwtProvider.getMemberId(claims);	// 누구 쿠폰인지
		
		// 4. 지문으로 장부에서 찾기
		RefreshToken saved = refreshTokenDao.findByTokenHash(sha256(refreshToken));
		if (saved == null) {
			// 도장은 진짜인데 장부에 없음 = 이미 쓴 쿠폰이 또 옴 = 도둑!
			refreshTokenDao.deleteByMemberId(memberId);	// 그 회원 쿠폰 전부 폐기
			throw new AuthException("INVALID_REFRESH_TOKEN", "다시 로그인해 주세요.");
		}
		
		// 5. 회전: 헌 쿠폰 지우고 -> 새 팔찌 + 새 쿠폰
		refreshTokenDao.deleteById(saved.getId());
		String accessToken = jwtProvider.createAccessToken(memberId);
		String newRefreshToken = issueRefreshToken(memberId);
		
		// 6. body는 JSON으로, 새 쿠폰은 컨트롤러가 쿠키로
		return new RefreshResult(new TokenResponse(accessToken), newRefreshToken);
	}
	
	@Override
	@Transactional
	public void logout(String refreshToken) {
		if(refreshToken == null) return;		// 쿠키 없으면 지울 것도 없음
		refreshTokenDao.deleteByTokenHash(sha256(refreshToken));	// 그 쿠폰만 장부에서 삭제
	}
	

	private String issueRefreshToken(Long memberId) {
		String refreshToken = jwtProvider.createRefreshToken(memberId); // 14일 쿠폰 찍기

		RefreshToken row = new RefreshToken(); // 장부 한 줄 그릇
		row.setMemberId(memberId); // 누구 쿠폰
		row.setTokenHash(sha256(refreshToken)); // 원본 말고 지문만
		row.setExpiresAt(LocalDateTime.now().plus(Duration.ofMillis(jwtProvider.getRefreshMs()))); // 지금 + 14일
		refreshTokenDao.insert(row); // 장부에 적기

		return refreshToken; // 원본은 손님에게만 (쿠키로)
	}

	// 쿠폰 → 지문(64글자). 같은 쿠폰은 항상 같은 지문, 지문으로 원본은 못 되돌림
	private String sha256(String value) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256"); // 지문 기계
			byte[] hash = md.digest(value.getBytes(StandardCharsets.UTF_8)); // 글자 → 지문(바이트 32개)
			return HexFormat.of().formatHex(hash); // 바이트 → "a3f9..." 64글자
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // 자바엔 SHA-256이 항상 있어서 사실상 안 일어남
		}
	}

	// 명세대로 이메일 가리기: giga@gmail.com → gi****@gmail.com
	private String maskEmail(String email) {
		int at = email.indexOf('@'); // @ 위치
		if (at <= 2)
			return email; // 앞부분이 너무 짧으면 그대로
		return email.substring(0, 2) + "****" + email.substring(at); // 앞 2글자 + **** + @부터 끝
	}

}
