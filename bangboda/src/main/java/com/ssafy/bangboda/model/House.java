package com.ssafy.bangboda.model;

import java.math.BigDecimal;   // 소수(면적, 좌표)를 정확하게 담는 타입
import java.time.LocalDate;    // 날짜만 (계약일)
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class House {
	private Long id;                 // id (DB가 자동으로 붙임)
	private String sourceKey;        // source_key: 거래 내용으로 만든 지문 (중복 막기)
	private String housingType;      // ROW_HOUSE / MULTI_HOUSE / OFFICETEL
	private String sggCode;          // 시군구 코드 11680
	private String region;           // "강남구 역삼동" (검색용)
	private String dong;             // "역삼동"
	private String jibun;            // 지번 (단독다가구는 없음)
	private String buildingName;     // 건물명 (단독다가구는 없음)
	private String title;            // 화면에 보일 이름
	private BigDecimal latitude;     // 위도 (카카오)
	private BigDecimal longitude;    // 경도 (카카오)
	private Long deposit;            // 보증금, 원 단위
	private Long rent;               // 월세, 원 단위 (0이면 전세)
	private BigDecimal area;         // 면적 ㎡
	private Integer floor;           // 층 (없을 수 있어서 int 말고 Integer)
	private Integer buildYear;       // 건축년도
	private LocalDate contractDate;  // 계약일
	private String contractTerm;     // 계약기간 "26.12~28.12"
	private String nearestStation;   // 가까운 역 (카카오)
	private Integer stationWalkMin;  // 역까지 도보 분
}