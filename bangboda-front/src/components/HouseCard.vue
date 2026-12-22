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
    <div v-if="house.area != null" class="thumb" title="면적 기준 예시 배치 (실제 도면 아님)">
      <RoomPlan :house="house" :scale="9" />
    </div>
    <div class="body">
      <div class="between">
        <RouterLink :to="`/houses/${house.id}`" class="title">
          <span v-if="house.label" class="chip ok">{{ house.label }}</span>
          {{ house.title }}
        </RouterLink>
        <span @click.stop><slot /></span>
      </div>
      <p class="price">{{ priceText(house.deposit, house.monthlyRent) }}</p>
      <p class="muted">
        {{ HOUSING_TYPES[house.housingType] }} · {{ areaText(house.area) }} · {{ floorText(house.floor) }}
        · {{ stationText(house.station) }}
      </p>
      <div class="row">
        <span class="chip">{{ house.contractDate }} 등록</span>
        <span v-if="house.reviewCount" class="chip blue">후기 {{ house.reviewCount }}</span>
        <!-- 값이 없어 확인 못 한 조건 -->
        <span v-for="c in house.uncheckedConditions" :key="c" class="chip warn">{{ UNCHECKED_NAMES[c] ?? c }} 추가 확인 필요</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.title { font-size: 15px; font-weight: 600; color: #333d4b; text-decoration: none; }
.price { margin: 2px 0; font-size: 19px; font-weight: 800; letter-spacing: -0.02em; }
.house p { margin: 4px 0; }
.house { display: flex; gap: 16px; align-items: center; cursor: pointer; transition: border-color 0.12s, box-shadow 0.12s; }
.house:hover { border-color: #c5d6fb; box-shadow: 0 4px 14px rgba(47, 111, 237, 0.08); }
.house:hover .title { color: var(--blue); }
.thumb { flex: 0 0 76px; height: 84px; display: flex; align-items: flex-end; justify-content: center; }
.body { flex: 1; min-width: 0; }
</style>
