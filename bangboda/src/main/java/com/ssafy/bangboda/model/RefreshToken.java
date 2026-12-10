package com.ssafy.bangboda.model;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RefreshToken {
	private Long id;                  // id (장부 줄 번호)
	private Long memberId;            // member_id (누구 쿠폰인지)
	private String tokenHash;         // token_hash (쿠폰 지문, 64글자)
	private LocalDateTime expiresAt;  // expires_at (쿠폰 끝나는 시각)
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}