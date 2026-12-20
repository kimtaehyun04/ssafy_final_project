package com.ssafy.bangboda.dto;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

// 매물 검색 조건 상자. 주소 뒤 ?keyword=역삼&rentMax=70... 을 스프링이 이름 맞춰 setter로 채워 줌
// 값이 null이면 "그 조건은 안 씀"
@Getter
@Setter
public class HouseSearchCondition {
	private String keyword;          // 지역·역·건물 이름 검색어 "역삼"
	private Integer depositMax;      // 보증금 상한 (만원)
	private Integer rentMax;         // 월세 상한 (만원)
	private String housingType;      // "ROW_HOUSE,OFFICETEL" 처럼 콤마로 여러 개
	private Integer areaMin;         // 최소 면적 ㎡
	private Integer walkMinMax;      // 역 도보 N분 이내
	private Boolean excludeLowFloor; // true면 1층·반지하 빼기
	private Integer recentMonths;    // 최근 N개월 계약만
	private Boolean hasReview;       // true면 후기 있는 매물만
	private String sort = "RENT";    // 정렬, 기본 월세 낮은 순
	private Double swLat, swLng, neLat, neLng; // 지도 네모 영역 (남서쪽 점, 북동쪽 점)
	private int page = 1;            // 몇 쪽
	private int size = 10;           // 한 쪽에 몇 개

	private Long planId;             // #15 전용: 이 플랜에 담겼는지 같이 확인 (주소로는 안 받음, 서버가 넣음)

	// ---- 아래는 XML이 쓰는 계산 값 (get으로 시작하면 XML에서 #{이름}으로 부를 수 있음) ----

	// "ROW_HOUSE,OFFICETEL" → ["ROW_HOUSE", "OFFICETEL"] (XML foreach로 IN (...) 만들 때)
	public List<String> getHousingTypes() {
		if (housingType == null || housingType.isBlank()) return null;
		return List.of(housingType.split(","));
	}

	// 만원 → 원 (DB는 원 단위라서)
	public Long getDepositMaxWon() { return depositMax == null ? null : depositMax * 10000L; }
	public Long getRentMaxWon() { return rentMax == null ? null : rentMax * 10000L; }

	// 이상한 값 막기: page는 1 이상, size는 1~100
	public int getPage() { return Math.max(page, 1); }
	public int getSize() { return Math.min(Math.max(size, 1), 100); }

	// 몇 개 건너뛸지: 3쪽, 10개씩이면 20개 건너뜀
	public int getOffset() { return (getPage() - 1) * getSize(); }

	// 지도 영역 4개가 다 왔을 때만 영역 검색
	public boolean isMapArea() { return swLat != null && swLng != null && neLat != null && neLng != null; }
}
