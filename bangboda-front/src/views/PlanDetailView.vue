<script setup>
// 와이어프레임: plan-detail
// 동재: 플랜 정보(#11) + 조건 맞는 매물·담기(#15~#17)
// 태현: 담은 매물 순위·점수(#14) → 아래 "담은 매물 비교" 자리에 넣기 (WBS 10.4)
import { onMounted, ref } from 'vue'
import { getPlan } from '../api/plans.js'
import MatchingHouses from '../components/MatchingHouses.vue'

const props = defineProps({ planId: { type: String, required: true } })

const plan = ref(null)
const error = ref('')
const WEIGHT_NAMES = { cost: '비용', transit: '교통', noise: '방음', light: '채광', facility: '시설' }

onMounted(async () => {
  try {
    plan.value = await getPlan(props.planId)
  } catch (e) {
    error.value = e.message // 남의 플랜이면 403 "내 플랜만 볼 수 있어요."
  }
})

// 담기/빼기가 일어나면 담은 매물 비교(#14)를 새로고침할 자리
function onHousesChanged() {
  // TODO(태현): #14 목록 다시 불러오기
}
</script>

<template>
  <section>
    <p v-if="error" class="error">{{ error }}</p>

    <template v-else-if="plan">
      <div class="between">
        <h1>{{ plan.name }} <span v-if="plan.withPet" class="chip">🐾 반려동물</span></h1>
        <RouterLink :to="`/plans/${plan.id}/edit`" class="btn">조건 수정</RouterLink>
      </div>

      <!-- 플랜 조건 요약 -->
      <div class="card">
        <div class="row">
          <span class="chip">지역 {{ plan.requiredConditions.region ?? '상관없음' }}</span>
          <span class="chip">보증금 {{ plan.requiredConditions.depositMax ?? '상관없음' }}{{ plan.requiredConditions.depositMax != null ? '만 이하' : '' }}</span>
          <span class="chip">월세 {{ plan.requiredConditions.rentMax ?? '상관없음' }}{{ plan.requiredConditions.rentMax != null ? '만 이하' : '' }}</span>
          <span class="chip">면적 {{ plan.requiredConditions.areaMin ?? '상관없음' }}{{ plan.requiredConditions.areaMin != null ? '㎡ 이상' : '' }}</span>
          <span v-if="plan.moveInDate" class="chip">입주 {{ plan.moveInDate }}</span>
        </div>
        <p class="muted weights">
          중요도:
          <span v-for="(name, key) in WEIGHT_NAMES" :key="key">{{ name }} {{ plan.weights[key] }}% </span>
        </p>
      </div>

      <!-- 담은 매물 비교·추천 (#14) : 태현 WBS 10.4 -->
      <div class="card">
        <h2>담은 매물 비교</h2>
        <p class="todo">TODO(태현): #14 순위·점수·다음 할 일</p>
      </div>

      <!-- 조건 맞는 매물 + 담기 (#15~#17) -->
      <div class="card">
        <MatchingHouses :plan-id="planId" @changed="onHousesChanged" />
      </div>
    </template>
  </section>
</template>

<style scoped>
h2 { font-size: 16px; margin: 0 0 8px; }
.weights { margin: 10px 0 0; }
.card + .card { margin-top: 12px; }
</style>
