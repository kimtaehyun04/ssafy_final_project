package com.ssafy.bangboda.model;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter // Lombok: getId(), setId() 같은 메서드를 자동으로 만들어 줌
public class Member {
	private Long id; // id (회원 번호)
	private String googleSub; // google_sub (구글이 주는 고유 번호, 사람마다 다름)
	private String email; // email
	private String nickname; // nickname (처음 가입 땐 비어 있음)
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}