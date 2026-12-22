<script setup>
// 위에서 내려다본 평면도 (SVG)
// - 매물 카드: 작게, 모든 카드가 같은 축척(scale) → 방 크기를 눈으로 비교
// - 매물 상세: 크게, 칸 이름·㎡·가구까지 (detailed)
import { computed } from 'vue'
import { makeLayout } from '../utils/roomLayout.js'

const props = defineProps({
  house: { type: Object, required: true },
  scale: { type: Number, default: 10 },      // 1m = 몇 px
  detailed: { type: Boolean, default: false }, // 칸 이름·면적·가구 보이기
})

const L = computed(() => makeLayout(props.house))
const PAD = computed(() => (props.detailed ? 28 : 4))  // 치수선 자리
const px = (m) => m * props.scale

// 칸 바닥 색: 방은 장판색, 욕실은 타일색...
const FLOOR = { room: '#f3e9d6', living: '#f7f1e4', kitchen: '#eee6d8', bath: '#dfe8ea', hall: '#e9e5dd' }

// 벽 한 줄을 "구멍(문·창문)을 뺀 토막들"로 자르기
function pieces(w) {
  const len = Math.hypot(w.x2 - w.x1, w.y2 - w.y1)
  const ux = (w.x2 - w.x1) / len
  const uy = (w.y2 - w.y1) / len
  const at = (t) => [w.x1 + ux * t, w.y1 + uy * t]
  const solid = []
  let t = 0
  for (const o of [...w.openings].sort((a, b) => a.at - b.at)) {
    if (o.at > t) solid.push([at(t), at(o.at)])
    t = o.at + o.width
  }
  if (t < len) solid.push([at(t), at(len)])
  return { solid, ux, uy, at }
}

const wallLines = computed(() =>
  L.value.walls.map((w) => {
    const { solid, ux, uy, at } = pieces(w)
    // 문: 경첩에서 90도로 열린 문짝 + 호(arc). 창문: 얇은 두 줄
    const doors = []
    const windows = []
    for (const o of w.openings) {
      const [sx, sy] = at(o.at)
      const [ex, ey] = at(o.at + o.width)
      if (o.kind === 'open') continue                  // 문 없이 트인 곳은 아무것도 안 그림
      if (o.kind === 'door') {
        // 벽에 수직인 방향(-uy, ux)으로 문짝이 열린 모양. 가로벽이면 아래(안쪽), 세로벽이면 왼쪽
        const tipX = sx - uy * o.width
        const tipY = sy + ux * o.width
        doors.push({ sx, sy, ex, ey, tipX, tipY, r: o.width })
      } else {
        windows.push({ sx, sy, ex, ey, nx: -uy, ny: ux })
      }
    }
    return { outer: w.outer, solid, doors, windows }
  }),
)

const furnitureShape = {
  bed: (f) => [`M${px(f.x)} ${px(f.y) + 0.35 * props.scale} h${px(f.w)}`], // 베개 줄
  toilet: () => [],
  sink: () => [],
  kitchen: () => [],
  fridge: (f) => [`M${px(f.x)} ${px(f.y)} l${px(f.w)} ${px(f.d)}`],
  closet: (f) => [`M${px(f.x)} ${px(f.y)} l${px(f.w)} ${px(f.d)} M${px(f.x + f.w)} ${px(f.y)} l${-px(f.w)} ${px(f.d)}`],
  desk: () => [],
  table: () => [],
  sofa: (f) => [`M${px(f.x)} ${px(f.y + f.d * 0.3)} h${px(f.w)}`],
  shoes: () => [],
}
</script>

<template>
  <svg
    class="plan"
    :width="px(L.wDraw) + PAD * 2"
    :height="px(L.dDraw) + PAD * 2"
    :viewBox="`${-PAD} ${-PAD} ${px(L.wDraw) + PAD * 2} ${px(L.dDraw) + PAD * 2}`"
    role="img"
    :aria-label="`${L.kindName} 예시 평면도, ${L.area}제곱미터`"
  >
    <!-- 바닥 -->
    <rect v-for="(r, i) in L.rooms" :key="'f' + i" :x="px(r.x)" :y="px(r.y)" :width="px(r.w)" :height="px(r.d)" :fill="FLOOR[r.type]" />

    <!-- 가구 (상세에서만) -->
    <g v-if="detailed" class="furniture">
      <g v-for="(f, i) in L.furniture" :key="'u' + i">
        <rect :x="px(f.x)" :y="px(f.y)" :width="px(f.w)" :height="px(f.d)" :rx="f.type === 'toilet' ? 4 : 1" />
        <path v-for="(d, j) in furnitureShape[f.type]?.(f) ?? []" :key="j" :d="d" />
      </g>
    </g>

    <!-- 벽 -->
    <g v-for="(w, i) in wallLines" :key="'w' + i">
      <line
        v-for="(s, j) in w.solid" :key="j"
        :x1="px(s[0][0])" :y1="px(s[0][1])" :x2="px(s[1][0])" :y2="px(s[1][1])"
        :stroke-width="w.outer ? (detailed ? 5 : 2.5) : (detailed ? 2.5 : 1.2)"
        class="wall" stroke-linecap="square"
      />
      <g v-for="(d, j) in w.doors" :key="'d' + j" class="door">
        <line :x1="px(d.sx)" :y1="px(d.sy)" :x2="px(d.tipX)" :y2="px(d.tipY)" />
        <path :d="`M${px(d.tipX)} ${px(d.tipY)} A${px(d.r)} ${px(d.r)} 0 0 0 ${px(d.ex)} ${px(d.ey)}`" />
      </g>
      <g v-for="(o, j) in w.windows" :key="'o' + j" class="window">
        <line :x1="px(o.sx)" :y1="px(o.sy)" :x2="px(o.ex)" :y2="px(o.ey)" />
        <line
          :x1="px(o.sx + o.nx * 0.08)" :y1="px(o.sy + o.ny * 0.08)"
          :x2="px(o.ex + o.nx * 0.08)" :y2="px(o.ey + o.ny * 0.08)"
        />
      </g>
    </g>

    <!-- 칸 이름 + ㎡ (상세에서만) -->
    <g v-if="detailed" class="labels">
      <template v-for="(r, i) in L.rooms" :key="'l' + i">
        <text v-if="r.name && r.w > 1.2" :x="px(r.x + r.w / 2)" :y="px(r.y + r.d / 2)">
          <tspan :x="px(r.x + r.w / 2)" class="name">{{ r.name }}</tspan>
          <tspan :x="px(r.x + r.w / 2)" dy="15" class="size">{{ r.area }}㎡ · {{ (r.area / 3.3058).toFixed(1) }}평</tspan>
        </text>
      </template>
    </g>

    <!-- 바깥 치수선 (상세에서만): 가로 W m, 깊이 D m -->
    <g v-if="detailed" class="dims">
      <line :x1="0" :y1="-14" :x2="px(L.wDraw)" :y2="-14" />
      <text :x="px(L.wDraw) / 2" :y="-18">{{ L.W }}m</text>
      <line :x1="-14" :y1="0" :x2="-14" :y2="px(L.dDraw)" />
      <text :x="-18" :y="px(L.dDraw) / 2" :transform="`rotate(-90 -18 ${px(L.dDraw) / 2})`">{{ L.D }}m</text>
    </g>
  </svg>
</template>

<style scoped>
.plan { display: block; }
.wall { stroke: var(--text); }
.door line, .door path { stroke: var(--text); stroke-width: 1; fill: none; }
.window line { stroke: #4a7fa8; stroke-width: 1.2; }
.furniture rect, .furniture path { fill: #fff; stroke: #8a8172; stroke-width: 1; }
.labels text { text-anchor: middle; fill: var(--text); }
.labels .name { font-size: 13px; font-weight: 700; }
.labels .size { font-size: 12px; fill: var(--sub); }
.dims line { stroke: var(--faint); stroke-width: 1; }
.dims text { font-size: 12px; fill: var(--sub); text-anchor: middle; }
</style>
