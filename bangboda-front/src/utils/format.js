// 화면에 보여 줄 글자 만들기 (여러 화면에서 같이 씀)

export const HOUSING_TYPES = {
  ROW_HOUSE: '빌라',
  MULTI_HOUSE: '단독·다가구',
  OFFICETEL: '오피스텔',
}

// 보증금 1500, 월세 70 → "1,500 / 70", 월세 0 → "전세 1,500"
export function priceText(deposit, monthlyRent) {
  const d = Number(deposit ?? 0).toLocaleString()
  return monthlyRent ? `${d} / ${monthlyRent}` : `전세 ${d}`
}

// 24.5 → "24.5㎡ (7.4평)"
export function areaText(area) {
  if (area == null) return '면적 정보 없음'
  return `${Number(area)}㎡ (${(area / 3.3058).toFixed(1)}평)`
}

// 7 → "7층", -1 → "반지하", null → "층 정보 없음"
export function floorText(floor) {
  if (floor == null) return '층 정보 없음'
  return floor < 1 ? '반지하' : `${floor}층`
}

// "역삼역 2호선", 5 → "역삼역 2호선 도보 5분"
export function stationText(station) {
  if (!station) return '역 정보 없음'
  return station.walkMin != null ? `${station.name} 도보 ${station.walkMin}분` : station.name
}

// 추가 확인 필요 조건 이름
export const UNCHECKED_NAMES = { FLOOR: '층수', STATION: '역 거리', AREA: '면적' }
