// 화면에 보여 줄 글자 만들기 (여러 화면에서 같이 씀)

export const HOUSING_TYPES = {
  ROW_HOUSE: '빌라',
  MULTI_HOUSE: '단독·다가구',
  OFFICETEL: '오피스텔',
}

// 만원 단위 숫자 → 읽기 쉬운 글자. 6000 → "6,000만원", 12150 → "1억 2,150만원", 10000 → "1억원"
export function manText(man) {
  if (man == null) return '—'
  const n = Math.round(Number(man))
  if (n === 0) return '0원'
  const eok = Math.floor(n / 10000)
  const rest = n % 10000
  if (!eok) return `${rest.toLocaleString()}만원`
  return rest ? `${eok}억 ${rest.toLocaleString()}만원` : `${eok}억원`
}

// 원 단위(순위 API 등) → 만원으로 바꿔서 manText. 60000000 → "6,000만원"
export function wonText(won) {
  return won == null ? '—' : manText(Number(won) / 10000)
}

// 보증금 1500, 월세 70 → "월세 1,500만원 / 70만원", 월세 0 → "전세 1억 2,150만원"
export function priceText(deposit, monthlyRent) {
  return monthlyRent ? `월세 ${manText(deposit ?? 0)} / ${manText(monthlyRent)}` : `전세 ${manText(deposit ?? 0)}`
}

// 지도 핀처럼 좁은 곳용: "전세 1.2억", "전세 6,000만", "월세 1,000/65" (핀은 좁아서 원 생략)
export function priceShort(deposit, monthlyRent) {
  const d = Number(deposit ?? 0)
  if (monthlyRent) return `월세 ${d.toLocaleString()}/${monthlyRent}`
  return d >= 10000 ? `전세 ${Number((d / 10000).toFixed(1))}억` : `전세 ${d.toLocaleString()}만`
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
