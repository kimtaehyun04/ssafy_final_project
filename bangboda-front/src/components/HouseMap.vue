<script setup>
// 매물 지도: 목록에 있는 매물을 핀으로 보여 주고, "이 지역에서 다시 검색" 버튼으로 지도 영역 검색
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadKakaoMap } from '../utils/kakaoMap.js'
import { priceShort } from '../utils/format.js'

const props = defineProps({ houses: { type: Array, default: () => [] } })
const emit = defineEmits(['search-area', 'select'])

const box = ref(null)     // 지도가 그려질 <div>
const error = ref('')
let kakao, map
let overlays = []         // 지금 지도에 올린 핀들 (다시 그릴 때 지우려고)

onMounted(async () => {
  try {
    kakao = await loadKakaoMap()
    // 처음 위치: 역삼역 근처
    map = new kakao.maps.Map(box.value, { center: new kakao.maps.LatLng(37.5006, 127.0365), level: 5 })
    drawPins()
  } catch (e) {
    error.value = e.message
  }
})

// 목록이 바뀌면 핀 다시 그리기
watch(() => props.houses, drawPins)

function drawPins() {
  if (!map) return
  overlays.forEach((o) => o.setMap(null)) // 옛 핀 지우기
  overlays = []
  const bounds = new kakao.maps.LatLngBounds()

  for (const h of props.houses) {
    if (h.lat == null || h.lng == null) continue // 좌표 없는 매물(단독다가구)은 핀 없음
    const pos = new kakao.maps.LatLng(h.lat, h.lng)
    // 핀 = 가격이 적힌 작은 말풍선
    const el = document.createElement('div')
    el.className = 'pin'
    el.textContent = priceShort(h.deposit, h.monthlyRent)
    el.onclick = () => emit('select', h.id)
    const overlay = new kakao.maps.CustomOverlay({ position: pos, content: el, yAnchor: 1.3 })
    overlay.setMap(map)
    overlays.push(overlay)
    bounds.extend(pos)
  }
  if (overlays.length > 0) map.setBounds(bounds) // 핀이 다 보이게 화면 맞추기
}

// 지금 보이는 네모 영역 → 부모에게 전달 (#5 swLat, swLng, neLat, neLng)
function searchHere() {
  if (!map) return
  const b = map.getBounds()
  const sw = b.getSouthWest()
  const ne = b.getNorthEast()
  emit('search-area', { swLat: sw.getLat(), swLng: sw.getLng(), neLat: ne.getLat(), neLng: ne.getLng() })
}

onBeforeUnmount(() => overlays.forEach((o) => o.setMap(null)))
</script>

<template>
  <div class="map-wrap" :class="{ unavailable: error }">
    <div ref="box" class="map"></div>
    <button v-if="!error" class="btn here" @click="searchHere">이 지역에서 다시 검색</button>
    <p v-if="error" class="map-error">{{ error }}</p>
  </div>
</template>

<style scoped>
.map-wrap { position: relative; }
.map { width: 100%; height: 360px; border-radius: 10px; background: var(--fill); }
.here { position: absolute; top: 10px; left: 50%; transform: translateX(-50%); z-index: 2; box-shadow: 0 1px 4px rgba(0,0,0,.2); }
.map-error { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; margin: 0; color: var(--faint); font-size: 14px; padding: 16px; text-align: center; }
/* 핀은 카카오가 지도 안에 넣는 요소라 :deep 으로 꾸밈 */
:deep(.pin) { background: var(--accent); color: #fff; font-size: 12px; font-weight: 700; padding: 6px 10px; border-radius: 6px; box-shadow: 0 2px 8px #321a1233; cursor: pointer; white-space: nowrap; }
.unavailable .map { display: none; }
.unavailable .map-error {
  position: static;
  min-height: 144px;
  border-radius: 10px;
  background: var(--fill);
  border: 1px solid var(--line);
  color: var(--sub);
  word-break: keep-all;
}
.here { white-space: nowrap; }
</style>
