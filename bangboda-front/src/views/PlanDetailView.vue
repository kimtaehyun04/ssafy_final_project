<script setup>
import { nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { getPlan } from '../api/plans.js'
import MatchingHouses from '../components/MatchingHouses.vue'
import PlanHouseComparison from '../components/PlanHouseComparison.vue'

const props = defineProps({
  planId: { type: String, required: true },
})

const plan = ref(null)
const error = ref('')
const comparisonRefreshKey = ref(0)
const route = useRoute()

const weightNames = {
  cost: '비용',
  transit: '교통',
  noise: '방음',
  light: '채광',
  facility: '시설',
}

watch(
  () => props.planId,
  async (planId, _previous, onCleanup) => {
    let active = true
    onCleanup(() => {
      active = false
    })

    plan.value = null
    error.value = ''

    try {
      const result = await getPlan(planId)
      if (active) plan.value = result
      // AI 정리 결과에서 넘어오면(#compare) 담은 매물 비교 칸으로 바로 내려 줌
      if (active && route.hash === '#compare') {
        await nextTick()
        document.getElementById('compare')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      }
    } catch (err) {
      if (active) error.value = err.message || '플랜을 불러오지 못했습니다.'
    }
  },
  { immediate: true },
)

function onHousesChanged() {
  comparisonRefreshKey.value++
}
</script>

<template>
  <section>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-else-if="!plan" role="status">플랜을 불러오는 중입니다.</p>

    <template v-else>
      <div class="between">
        <h1>
          {{ plan.name }}
          <span v-if="plan.withPet" class="chip">🐾 반려동물</span>
        </h1>
        <RouterLink :to="`/plans/${plan.id}/edit`" class="btn">조건 수정</RouterLink>
      </div>

      <div class="card">
        <div class="row">
          <span class="chip">지역 {{ plan.requiredConditions.region ?? '상관없음' }}</span>
          <span class="chip">
            보증금
            {{ plan.requiredConditions.depositMax == null
              ? '상관없음'
              : `${plan.requiredConditions.depositMax}만 이하` }}
          </span>
          <span class="chip">
            월세
            {{ plan.requiredConditions.rentMax == null
              ? '상관없음'
              : `${plan.requiredConditions.rentMax}만 이하` }}
          </span>
          <span class="chip">
            면적
            {{ plan.requiredConditions.areaMin == null
              ? '상관없음'
              : `${plan.requiredConditions.areaMin}㎡ 이상` }}
          </span>
          <span v-if="plan.moveInDate" class="chip">입주 {{ plan.moveInDate }}</span>
        </div>

        <p class="muted weights">
          중요도
          <span v-for="(name, key) in weightNames" :key="key">
            {{ name }} {{ plan.weights[key] }}%
          </span>
        </p>
      </div>

      <div id="compare" class="card compare-card">
        <PlanHouseComparison
          :plan-id="props.planId"
          :refresh-key="comparisonRefreshKey"
        />
      </div>

      <div class="card">
        <MatchingHouses :plan-id="props.planId" @changed="onHousesChanged" />
      </div>
    </template>
  </section>
</template>

<style scoped>
.compare-card { scroll-margin-top: 24px; }
.weights span { color: var(--accent); padding-inline: 8px; border-left: 1px solid var(--border); }
.weights {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 16px 0 0;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.card + .card {
  margin-top: 12px;
}
</style>