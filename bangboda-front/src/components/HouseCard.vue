<script setup>
// 매물 목록 카드 1장 (매물 찾기 #5, 플랜 조건 매물 #15에서 같이 씀)
// 오른쪽 버튼 자리는 <slot>으로 비워 둠 → 쓰는 화면이 "담기" 같은 버튼을 넣을 수 있음
import RoomPlan from './RoomPlan.vue'
import { HOUSING_TYPES, UNCHECKED_NAMES, areaText, floorText, priceText, stationText } from '../utils/format.js'

defineProps({ house: { type: Object, required: true } })
</script>

<template>
  <div class="card house" @click="$router.push(`/houses/${house.id}`)">
    <!-- 왼쪽: 예시 평면도. 모든 카드가 같은 축척(1m = 12px)이라 방 크기를 눈으로 비교 -->
    <div v-if="house.area != null" class="thumb" title="면적 기준 예시 배치 (실제 도면 아님)">
      <RoomPlan :house="house" :scale="12" />
    </div>
    <div class="body">
      <div class="between">
        <RouterLink :to="`/houses/${house.id}`" class="title">
          <span v-if="house.label" class="chip ok">{{ house.label }}</span>
          {{ house.title }}
        </RouterLink>
        <span v-if="$slots.default" @click.stop><slot /></span>
        <span v-else class="open" aria-hidden="true">→</span>
      </div>
      <p class="price">{{ priceText(house.deposit, house.monthlyRent) }}</p>
      <p class="muted">
        {{ HOUSING_TYPES[house.housingType] }} · {{ areaText(house.area) }} · {{ floorText(house.floor) }}
        · {{ stationText(house.station) }}
      </p>
      <div class="row">
        <span class="chip">{{ house.contractDate }} 계약</span>
        <span v-if="house.reviewCount" class="chip blue">후기 {{ house.reviewCount }}</span>
        <!-- 값이 없어 확인 못 한 조건 -->
        <span v-for="c in house.uncheckedConditions" :key="c" class="chip warn">{{ UNCHECKED_NAMES[c] ?? c }} 추가 확인 필요</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.title { font: 600 18px/1.5 var(--serif); overflow-wrap: anywhere; color: var(--text); text-decoration: none; }
.price { margin: 2px 0; font-size: 17px; font-weight: 600; color: var(--accent); letter-spacing: -0.02em; }
.house p { margin: 4px 0; }
.house { display: flex; gap: 16px; align-items: center; cursor: pointer; }
.house:hover .title { color: var(--accent); }
.thumb { flex: 0 0 108px; height: 114px; border-radius: 0; background: var(--fill); display: flex; align-items: center; justify-content: center; }
.body { flex: 1; min-width: 0; }
.thumb :deep(svg) { max-width: 94%; max-height: 94%; }
.card.house {
  border: 0;
  border-top: 1px solid var(--line);
  padding: 22px 0;
  margin: 0;
  background-color: transparent;
  transition: background .2s;
}
.open {
  display: grid; place-items: center; width: 26px; height: 26px;
  color: white; background: var(--text); border-radius: 3px;
  transition: transform .25s;
}
.house:hover .open { transform: translateX(-4px); }
.card.house:hover { background-color: var(--fill); }
.house .chip:not(.warn,.blue,.ok) { background: none; padding: 0; color: var(--faint); }
@media (max-width: 560px) {
  .house { gap: 12px; }
  .thumb { flex-basis: 72px; height: 92px; }
  .price, .title { font-size: 16px; }
  .house .muted { font-size: 13px; }
}
</style>
