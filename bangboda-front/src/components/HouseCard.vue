<script setup>
// 매물 목록 카드 1장 (매물 찾기 #5, 플랜 조건 매물 #15에서 같이 씀)
// 오른쪽 버튼 자리는 <slot>으로 비워 둠 → 쓰는 화면이 "담기" 같은 버튼을 넣을 수 있음
import RoomPlan from './RoomPlan.vue'
import { HOUSING_TYPES, UNCHECKED_NAMES, areaText, floorText, priceText, stationText } from '../utils/format.js'

defineProps({ house: { type: Object, required: true } })
</script>

<template>
  <div class="card house" @click="$router.push(`/houses/${house.id}`)">
    <!-- 왼쪽: 예시 평면도. 모든 카드가 같은 축척(1m = 9px)이라 방 크기를 눈으로 비교 -->
    <div class="thumb" title="면적 기준 예시 배치 (실제 도면 아님)">
      <RoomPlan v-if="house.area != null" :house="house" :scale="9" />
    </div>
    <!-- 집 구할 때 보는 순서대로: 가격 → 방 → 이름·위치 -->
    <div class="body">
      <p class="price">{{ priceText(house.deposit, house.monthlyRent) }}</p>
      <p class="room">{{ HOUSING_TYPES[house.housingType] }} {{ areaText(house.area) }}, {{ floorText(house.floor) }}</p>
      <p class="where">
        <span v-if="house.label" class="chip ok">{{ house.label }}</span>
        <RouterLink :to="`/houses/${house.id}`" class="title">{{ house.title }}</RouterLink>
        <span>{{ stationText(house.station) }}</span>
      </p>
      <p class="etc">
        <span v-if="house.reviewCount" class="review">후기 {{ house.reviewCount }}개</span>
        <span>{{ house.contractDate }} 등록</span>
        <!-- 값이 없어 확인 못 한 조건 -->
        <span v-for="c in house.uncheckedConditions" :key="c" class="warn">{{ UNCHECKED_NAMES[c] ?? c }} 추가 확인 필요</span>
      </p>
    </div>
    <span class="side" @click.stop><slot /></span>
  </div>
</template>

<style scoped>
.house { display: grid; grid-template-columns: 84px minmax(0, 1fr) auto; gap: 0 18px; align-items: center; cursor: pointer; }
.thumb { min-height: 84px; display: flex; align-items: center; justify-content: center; }
.body p { margin: 3px 0 0; }
.price { font-size: 20px; font-weight: 700; letter-spacing: -0.02em; font-variant-numeric: tabular-nums; }
.room { font-size: 15px; }
.where, .etc { display: flex; flex-wrap: wrap; gap: 0 10px; font-size: 14px; color: var(--sub); }
.title { color: var(--text); font-weight: 600; text-decoration: none; overflow-wrap: anywhere; }
.title:focus-visible { outline: 2px solid var(--blue); outline-offset: 3px; }
.review { color: var(--text); font-weight: 600; }
.warn { color: var(--orange); }
.side :deep(.btn) { white-space: nowrap; }
@media (hover: hover) { .house:hover .title { text-decoration: underline; text-underline-offset: 4px; } }
@media (max-width: 560px) { .house { column-gap: 12px; } }
</style>
