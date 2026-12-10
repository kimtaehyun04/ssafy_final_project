package com.ssafy.bangboda.dto;

// 명세 #1 응답: { "accessToken": "...", "isNewMember": true, 
			//"member": { "id": 1, "nickname": null, "email": "gi****@gmail.com" } }
public record LoginResponse(
		String accessToken, 	// 30분 팔찌
		boolean isNewMember, // 방금 가입했나? (true면 프론트가 닉네임 화면으로)
		MemberInfo member) {		// 회원정보 (아래 작은 상자)

	//	"member" 칸 안에 또 칸이 있어서 -> 상자 안의 작은 상자
	public record MemberInfo(Long id, String nickname, String email) {
	}
}