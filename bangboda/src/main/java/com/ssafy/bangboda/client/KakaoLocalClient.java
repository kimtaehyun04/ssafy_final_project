package com.ssafy.bangboda.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class KakaoLocalClient {

	private final RestClient client;

	// ${kakao.rest-key:} 끝의 ':' = 키 파일 없어도(태현님 PC) 서버는 켜지게
	public KakaoLocalClient(@Value("${kakao.rest-key:}") String restKey) {
		this.client = RestClient.builder()
				.baseUrl("https://dapi.kakao.com")                     // 모든 요청 앞에 붙는 주소
				.defaultHeader("Authorization", "KakaoAK " + restKey)  // 카카오 규칙: 키는 주소가 아니라 헤더에 "KakaoAK 키"
				.build();
	}

	// 1) 주소 → 좌표. 못 찾으면 null
	public Place findAddress(String address) {
		KakaoResponse res = client.get()
				// queryParam: ?query=서울 강남구... 를 붙여 줌. 한글·공백은 스프링이 알아서 인코딩
				.uri(u -> u.path("/v2/local/search/address.json").queryParam("query", address).build())
				.retrieve()
				.body(KakaoResponse.class); // JSON → KakaoResponse record로 자동 변환
		return (res == null || res.documents().isEmpty()) ? null : res.documents().get(0); // 첫 번째 결과만
	}

	// 2) 좌표 → 가장 가까운 지하철역. 2km 안에 없으면 null
	public Place findNearestStation(String x, String y) {
		KakaoResponse res = client.get()
				.uri(u -> u.path("/v2/local/search/category.json")
						.queryParam("category_group_code", "SW8") // SW8 = 지하철역 (카카오가 정한 코드)
						.queryParam("x", x).queryParam("y", y)   // 기준 좌표 (x=경도, y=위도)
						.queryParam("radius", 2000)              // 반경 2km 안에서만
						.queryParam("sort", "distance")          // 가까운 순 → 0번째가 제일 가까운 역
						.build())
				.retrieve()
				.body(KakaoResponse.class);
		return (res == null || res.documents().isEmpty()) ? null : res.documents().get(0);
	}

	// 카카오 응답 모양: { "documents": [ {...}, {...} ], "meta": {...} }
	// 필요한 documents만 받고, meta는 안 적어서 무시됨
	public record KakaoResponse(List<Place> documents) {}

	// documents 안의 한 칸. JSON 이름과 똑같이 적어야 값이 들어옴 (그래서 place_name에 밑줄)
	// 주소 검색 결과엔 x, y만 있고 / 역 검색 결과엔 x, y, place_name, distance가 다 있음. 없는 칸은 null
	public record Place(String x, String y, String place_name, String distance) {}
}