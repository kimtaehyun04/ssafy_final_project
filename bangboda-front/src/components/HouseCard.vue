<script setup>
// 매물 목록 카드 1장 (매물 찾기 #5, 플랜 조건 매물 #15에서 같이 씀)
// 오른쪽 버튼 자리는 <slot>으로 비워 둠 → 쓰는 화면이 "담기" 같은 버튼을 넣을 수 있음
import { HOUSING_TYPES, UNCHECKED_NAMES, areaText, floorText, priceText, stationText } from '../utils/format.js'

defineProps({ house: { type: Object, required: true } })
</script>

<template>
  <div class="card house">
    <div class="between">
      <RouterLink :to="`/houses/${house.id}`" class="title">
        <span v-if="house.label" class="chip ok">{{ house.label }}</span>
        {{ house.title }}
      </RouterLink>
      <slot />
    </div>
    <p class="price">{{ priceText(house.deposit, house.monthlyRent) }} <span class="muted">만원</span></p>
    <p class="muted">
      {{ HOUSING_TYPES[house.housingType] }} · {{ areaText(house.area) }} · {{ floorText(house.floor) }}
      · {{ stationText(house.station) }}
    </p>
    <div class="row">
      <span class="chip">{{ house.contractDate }} 계약</span>
      <span v-if="house.reviewCount" class="chip">후기 {{ house.reviewCount }}</span>
      <!-- 값이 없어 확인 못 한 조건 -->
      <span v-for="c in house.uncheckedConditions" :key="c" class="chip warn">{{ UNCHECKED_NAMES[c] ?? c }} 추가 확인 필요</span>
    </div>
  </div>
</template>

<style scoped>
.title { font-weight: 700; text-decoration: none; }
.price { margin: 6px 0 2px; font-size: 18px; font-weight: 700; }
.house p { margin: 4px 0; }
</style>
