// 매물 하나 → "예시 방 배치" 만들기 (평면도 RoomPlan.vue, 3D Room3D.vue가 같이 씀)
//
// 왜 필요한가: 국토부 실거래 데이터에는 도면이 없고 면적·주택 유형·층·건축년도만 있음.
// 그래서 "이 면적·이 유형이면 보통 이런 구조"라는 규칙으로 배치를 만들어 보여 줌.
// → 화면에는 꼭 "실제 도면 아님, 면적 기준 예시 배치"라고 적을 것.
//
// 규칙 (전용면적 기준)
//   20㎡ 미만  → 오픈형 원룸   (방 + 욕실, 주방은 방 안 벽쪽)
//   20~30㎡   → 분리형 원룸   (방 + 주방 칸 + 욕실)
//   30~45㎡   → 투룸          (방 2 + 거실·주방 + 욕실)
//   45㎡ 이상  → 쓰리룸        (방 3 + 거실·주방 + 욕실)
// 같은 면적이라도 매물 id로 정한 "씨앗값"에 따라 가로세로 비율·좌우 반전·방 나누는 위치가 달라짐
// → 매물마다 모양이 다르지만, 같은 매물은 새로고침해도 항상 같은 모양.
//
// 좌표: 단위 m. x = 가로(왼→오), y = 깊이(현관 쪽 0 → 창문 쪽 D)

// 씨앗값으로 0~1 사이 숫자를 차례로 만들어 주는 함수 (같은 씨앗 → 같은 숫자들)
function seededRandom(seed) {
  let a = (Number(seed) || 1) * 2654435761 >>> 0
  return () => {
    a = (a + 0x6d2b79f5) >>> 0
    let t = a
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

const between = (rand, min, max) => min + (max - min) * rand()
const round1 = (n) => Math.round(n * 10) / 10

// 주택 유형별 "깊이 ÷ 가로" 비율 범위: 오피스텔은 좁고 긴 편, 빌라는 네모에 가까움
const RATIO = { OFFICETEL: [1.45, 1.9], ROW_HOUSE: [1.05, 1.4], MULTI_HOUSE: [1.15, 1.5] }

export const LAYOUT_NAMES = { OPEN: '오픈형 원룸', SPLIT: '분리형 원룸', TWO: '투룸', THREE: '쓰리룸' }

export function layoutKind(area) {
  if (area < 20) return 'OPEN'
  if (area < 30) return 'SPLIT'
  if (area < 45) return 'TWO'
  return 'THREE'
}

export function makeLayout(house) {
  const area = Number(house?.area) || 20
  const rand = seededRandom(house?.id ?? Math.round(area * 10))
  const [rMin, rMax] = RATIO[house?.housingType] ?? RATIO.ROW_HOUSE

  // 1) 바깥 네모: 가로 W × 깊이 D = 면적
  const ratio = between(rand, rMin, rMax)
  let W = Math.sqrt(area / ratio)
  W = Math.max(W, 2.8)            // 너무 좁으면 침대도 안 들어감
  const D = area / W

  const kind = layoutKind(area)
  const rooms = []                // 칸: { name, type, x, y, w, d }
  const walls = []                // 벽: { x1, y1, x2, y2, outer, openings: [{ at, width, kind }] }
  const furniture = []            // 가구: { type, x, y, w, d, h }

  const room = (name, type, x, y, w, d) => rooms.push({ name, type, x, y, w, d })
  const wall = (x1, y1, x2, y2, openings = [], outer = false) => walls.push({ x1, y1, x2, y2, openings, outer })
  const put = (type, x, y, w, d, h) => furniture.push({ type, x, y, w, d, h })

  // 욕실 크기: 면적이 클수록 조금 넓게
  const bw = Math.min(between(rand, 1.5, 1.8) + (area > 40 ? 0.3 : 0), W * 0.4)
  const bd = between(rand, 1.9, 2.3)
  const entranceAt = bw + 0.15    // 현관문 위치 (앞벽, 욕실 옆)

  // 욕실 + 변기·세면대 (모든 구조에 공통, 왼쪽 앞)
  function bathroom() {
    room('욕실', 'bath', 0, 0, bw, bd)
    wall(bw, 0, bw, bd, [{ at: bd - 0.85, width: 0.7, kind: 'door' }])   // 욕실 문은 복도 쪽
    wall(0, bd, bw, bd)
    put('toilet', 0.15, 0.15, 0.4, 0.65, 0.4)
    put('sink', bw - 0.6, 0.1, 0.5, 0.4, 0.85)
    if (bd >= 1.9) put('shower', 0, bd - 0.9, Math.min(0.85, bw - 0.7), 0.9, 2.0)    // 샤워 부스 (안쪽 구석)
  }
  // 침대를 방 안쪽 구석에
  function bed(x, y, w, d, big = false) {
    const bwid = big ? 1.5 : 1.1
    put('bed', x + w - bwid - 0.1, y + d - 2.05, bwid, 2.0, 0.45)
  }

  if (kind === 'OPEN' || kind === 'SPLIT') {
    bathroom()
    put('shoes', entranceAt + 0.95, 0.05, 0.9, 0.35, 1.0)     // 신발장 (현관문 옆)

    if (kind === 'OPEN') {
      // 방 하나가 욕실 뒤까지 다 차지. 주방은 방 왼쪽 벽을 따라 싱크대 한 줄
      const hd = Math.min(1.3, bd)
      room('현관', 'hall', bw, 0, W - bw, hd)
      room('', 'room', bw, hd, W - bw, bd - hd)                  // 현관과 방 사이 (욕실 옆 복도)
      room('방', 'room', 0, bd, W, D - bd)
      // 세탁기 + 싱크대 한 줄 (방 왼쪽 벽)
      const kl = Math.min(2.0, D - bd - 3.0)
      if (kl >= 1.0) {
        put('washer', 0.1, bd + 0.1, 0.6, 0.6, 0.85)
        put('kitchen', 0.1, bd + 0.72, 0.6, kl, 0.9)
      } else put('kitchen', 0.1, bd + 0.1, 0.6, Math.max(1.0, D - bd - 2.4), 0.9)
      put('fridge', W - 0.7, 0.45, 0.65, 0.65, 1.7)
      bed(0, bd, W, D - bd)
      put('desk', 0.1, D - 0.85, 1.2, 0.6, 0.75)
    } else {
      // 분리형: 앞쪽(욕실 옆) = 현관+주방, 문 달린 벽 뒤 = 방
      room('주방·현관', 'kitchen', bw, 0, W - bw, bd)
      room('방', 'room', 0, bd, W, D - bd)
      wall(bw, bd, W, bd, [{ at: Math.max(0.1, (W - bw) * 0.5 - 0.42), width: 0.85, kind: 'door' }])
      if (bd - 0.5 >= 1.6) {
        put('washer', W - 0.7, 0.4, 0.6, 0.6, 0.85)
        put('kitchen', W - 0.7, 1.02, 0.6, bd - 1.12, 0.9)
      } else put('kitchen', W - 0.7, 0.4, 0.6, bd - 0.5, 0.9)
      put('fridge', bw + 0.1, bd - 0.75, 0.65, 0.65, 1.7)
      bed(0, bd, W, D - bd)
      put('desk', 0.1, D - 0.85, 1.2, 0.6, 0.75)
      put('closet', 0.05, bd + 0.1, 0.6, 1.2, 2.0)
    }
    // 바깥벽: 앞(현관문) / 뒤(창문)
    wall(0, 0, W, 0, [{ at: entranceAt, width: 0.9, kind: 'door' }], true)
    wall(0, D, W, D, [{ at: W * 0.2, width: W * 0.6, kind: 'window' }], true)
  }

  if (kind === 'TWO') {
    bathroom()
    const f = D * between(rand, 0.38, 0.46)                    // 앞쪽 = 거실·주방
    const s = W * between(rand, 0.48, 0.6)                     // 뒤쪽 방 2개 나누는 위치
    room('거실·주방', 'living', bw, 0, W - bw, f)
    room('', 'living', 0, bd, bw, f - bd)                       // 욕실 뒤 남는 자리도 거실
    room('방 1', 'room', 0, f, s, D - f)
    room('방 2', 'room', s, f, W - s, D - f)
    wall(0, f, W, f, [
      { at: s * 0.5 - 0.4, width: 0.85, kind: 'door' },
      { at: s + (W - s) * 0.5 - 0.4, width: 0.85, kind: 'door' },
    ])
    wall(s, f, s, D)
    const kw = Math.min(2.3, W - entranceAt - 1.2)              // 싱크대가 현관문을 막지 않게
    put('kitchen', W - kw - 0.1, 0.05, kw, 0.6, 0.9)
    put('fridge', W - 0.7, 0.7, 0.65, 0.65, 1.7)
    put('table', bw + 0.4, f - 1.3, 1.2, 0.8, 0.75)
    put('plant', W - 0.55, f - 0.55, 0.4, 0.4, 1.0)
    bed(0, f, s, D - f, true)
    bed(s, f, W - s, D - f)
    wall(0, 0, W, 0, [{ at: entranceAt, width: 0.9, kind: 'door' }], true)
    wall(0, D, W, D, [
      { at: s * 0.2, width: s * 0.6, kind: 'window' },
      { at: s + (W - s) * 0.2, width: (W - s) * 0.6, kind: 'window' },
    ], true)
  }

  if (kind === 'THREE') {
    bathroom()
    const f1 = Math.max(bd, D * between(rand, 0.28, 0.33))     // 앞줄: 욕실·현관·방 3
    const f2 = D * between(rand, 0.55, 0.62)                   // 가운데: 거실·주방
    const r3 = Math.min(between(rand, 2.6, 3.1), W - bw - 1.4) // 방 3 가로
    const s = W * between(rand, 0.52, 0.6)                     // 뒷줄: 안방 | 방 2
    room('현관', 'hall', bw, 0, W - bw - r3, f1)
    room('방 3', 'room', W - r3, 0, r3, f1)
    room('거실·주방', 'living', 0, f1, W, f2 - f1)
    if (f1 > bd) room('', 'living', 0, bd, bw, f1 - bd)
    room('안방', 'room', 0, f2, s, D - f2)
    room('방 2', 'room', s, f2, W - s, D - f2)
    wall(W - r3, 0, W - r3, f1)
    wall(bw, f1, W, f1, [
      { at: 0.05, width: W - r3 - bw - 0.15, kind: 'open' },            // 현관 → 거실 (문 없이 트임)
      { at: W - r3 - bw + 0.15, width: 0.85, kind: 'door' },           // 방 3 문은 왼쪽 끝 (침대 피해서)
    ])
    wall(0, f2, W, f2, [
      { at: s * 0.5 - 0.4, width: 0.85, kind: 'door' },
      { at: s + (W - s) * 0.5 - 0.4, width: 0.85, kind: 'door' },
    ])
    wall(s, f2, s, D)
    put('kitchen', 0.05, f1 + 0.1, 0.6, (f2 - f1) * 0.7, 0.9)
    put('sofa', W - 2.1, f2 - 1.0, 1.9, 0.85, 0.8)
    put('table', W * 0.4, f1 + 0.5, 1.2, 0.8, 0.75)
    put('plant', 0.1, f2 - 0.55, 0.4, 0.4, 1.0)
    bed(W - r3, 0, r3, f1)
    bed(0, f2, s, D - f2, true)
    bed(s, f2, W - s, D - f2)
    wall(0, 0, W, 0, [{ at: entranceAt, width: 0.9, kind: 'door' }], true)
    wall(0, D, W, D, [
      { at: s * 0.2, width: s * 0.6, kind: 'window' },
      { at: s + (W - s) * 0.2, width: (W - s) * 0.6, kind: 'window' },
    ], true)
    wall(W, f1, W, f2, [{ at: (f2 - f1) * 0.2, width: (f2 - f1) * 0.6, kind: 'window' }], true)
  }

  // 양옆 바깥벽 (THREE는 오른쪽 벽을 창문 칸 앞뒤로 나눠서 그림)
  wall(0, 0, 0, D, [], true)
  if (kind !== 'THREE') wall(W, 0, W, D, [], true)
  else {
    const win = walls.find((w) => w.outer && w.x1 === W && w.y1 > 0)
    wall(W, 0, W, win.y1, [], true)
    wall(W, win.y2, W, D, [], true)
  }

  // 벽걸이 에어컨: 방마다 옆 바깥벽 높은 곳 (오피스텔은 천장형이 많지만 여기선 벽걸이로 통일)
  for (const r of rooms) {
    if (r.type !== 'room' || !r.name) continue
    if (r.x < 0.01) put('aircon', 0.1, r.y + r.d * 0.35, 0.22, 0.85, 0.29)
    else if (r.x + r.w > W - 0.01) put('aircon', W - 0.32, r.y + r.d * 0.35, 0.22, 0.85, 0.29)
  }
  // 오피스텔은 창이 크고 낮음(통창에 가까움), 빌라는 허리 높이 이중창
  const tall = house?.housingType === 'OFFICETEL'
  for (const w of walls) for (const o of w.openings) if (o.kind === 'window') o.sill = tall ? 0.45 : 0.9

  // 2) 씨앗값 반반으로 좌우 뒤집기 → 욕실이 오른쪽에 있는 집도 생김
  if (rand() < 0.5) {
    for (const r of rooms) r.x = W - r.x - r.w
    for (const f of furniture) f.x = W - f.x - f.w
    for (const w of walls) {
      ;[w.x1, w.x2] = [W - w.x2, W - w.x1]
      // 가로벽이면 구멍 위치도 반대쪽 끝에서 다시 잼
      if (w.y1 === w.y2) for (const o of w.openings) o.at = w.x2 - w.x1 - o.at - o.width
    }
  }

  // 3) 칸마다 면적(㎡) 붙이기
  for (const r of rooms) r.area = round1(r.w * r.d)

  return { W: round1(W), D: round1(D), wDraw: W, dDraw: D, area, kind, kindName: LAYOUT_NAMES[kind], rooms, walls, furniture }
}
