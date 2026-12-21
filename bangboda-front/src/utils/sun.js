// 해 위치 계산 (서울 기준) — 3D 방에 햇빛이 어디로 드는지 보여 주려고 씀
// 직방 3D 단지투어의 "시간대·계절별 일조량"을 원룸 크기로 줄인 것
//
// 실거래 데이터에는 창문 방향이 없어서, 사용자가 "창이 어느 쪽인지"를 고르게 함
// → 방문할 때 체크리스트 "채광"과 같이 확인하도록 안내

const LAT = 37.5 * (Math.PI / 180) // 서울 위도
const rad = (d) => d * (Math.PI / 180)
const deg = (r) => r * (180 / Math.PI)

// 고를 수 있는 계절 (그 계절 대표 날짜, 1월 1일부터 며칠째인지)
export const SEASONS = {
  WINTER: { name: '겨울 (동지)', day: 355 },
  SPRING: { name: '봄·가을 (춘분)', day: 80 },
  SUMMER: { name: '여름 (하지)', day: 172 },
}

// 창이 바라보는 방향: 나침반 각도 (북 0, 동 90, 남 180, 서 270)
export const FACINGS = {
  S: { name: '남향', bearing: 180 },
  SE: { name: '남동향', bearing: 135 },
  SW: { name: '남서향', bearing: 225 },
  E: { name: '동향', bearing: 90 },
  W: { name: '서향', bearing: 270 },
  N: { name: '북향', bearing: 0 },
}

// 그날 그 시각 해의 높이(altitude)와 나침반 방향(bearing), 단위 도
// hour = 시계 시각 (13.5 = 오후 1시 30분). 서울은 표준시보다 해가 약 30분 늦게 남중해서 0.5시간 뺌
export function sunAt(day, hour) {
  const decl = rad(23.44) * Math.sin((2 * Math.PI * (284 + day)) / 365) // 적위: 계절에 따라 해가 높고 낮음
  const H = rad(15 * (hour - 0.5 - 12))                                // 시간각: 남중 0, 오후 +
  const alt = Math.asin(Math.sin(LAT) * Math.sin(decl) + Math.cos(LAT) * Math.cos(decl) * Math.cos(H))
  const azFromSouth = Math.atan2(Math.sin(H), Math.cos(H) * Math.sin(LAT) - Math.tan(decl) * Math.cos(LAT))
  return { altitude: deg(alt), bearing: (deg(azFromSouth) + 180 + 360) % 360 }
}

// 창 기준으로 해가 몇 도 옆에 있는지 (-180~180). 0이면 창 정면
export function relativeAngle(sunBearing, windowBearing) {
  return ((sunBearing - windowBearing + 540) % 360) - 180
}

// 그 계절에 창으로 해가 직접 드는 시간 (10분 간격으로 세어 봄)
// 조건: 해가 지평선 위 5도 이상 + 창 정면에서 좌우 80도 안쪽
export function directSunHours(day, windowBearing) {
  let count = 0
  let first = null
  let last = null
  for (let m = 4 * 60; m <= 21 * 60; m += 10) {          // 분 단위로 10분씩
    const s = sunAt(day, m / 60)
    if (s.altitude > 5 && Math.abs(relativeAngle(s.bearing, windowBearing)) < 80) {
      count++
      first ??= m
      last = m
    }
  }
  const fmt = (m) => `${Math.floor(m / 60)}시${m % 60 ? ` ${m % 60}분` : ''}`
  // 중간에 끊기면(북향 여름: 아침·저녁만) 시작~끝 대신 "아침·저녁"으로
  const continuous = first != null && (last - first) / 10 + 1 === count
  return {
    hours: Math.round((count / 6) * 10) / 10,
    range: first == null ? '' : continuous ? `${fmt(first)}~${fmt(last)}` : '아침·저녁 잠깐',
  }
}
