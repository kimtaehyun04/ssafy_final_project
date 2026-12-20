<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { requestAnalysis } from '../api/analyses.js'
import { getPlanHouseRankings } from '../api/plans.js'
import { createVisit } from '../api/visits.js'

const props = defineProps({
  planId: { type: String, required: true },
  refreshKey: { type: Number, default: 0 },
})

const router = useRouter()
const sort = ref('RECOMMEND')
const rankings = ref(null)
const loading = ref(true)
const loadError = ref('')
const retryKey = ref(0)
const actionError = ref('')
const pendingHouseId = ref(null)

const categories = {
  cost: '비용',
  transit: '교통',
  noise: '방음',
  light: '채광',
  facility: '시설',
}

const stages = {
  SAVED: '방문 전',
  VISITED: '방문 기록 있음',
  ANALYZED: 'AI 정리 완료',
}

const analysisStatuses = {
  PENDING: 'AI 정리 대기 중',
  RUNNING: 'AI 정리 진행 중',
  COMPLETED: 'AI 정리 완료',
  FAILED: 'AI 정리 실패',
}

const actionLabels = {
  ANALYZE: 'AI로 정리하기',
  VIEW_ANALYSIS: 'AI 정리 결과 보기',
  REVISIT: '방문 기록 이어서 확인',
}

watch(
  [() => props.planId, sort, () => props.refreshKey, retryKey],
  async ([planId, selectedSort], _previous, onCleanup) => {
    let active = true
    onCleanup(() => {
      active = false
    })

    loading.value = true
    loadError.value = ''
    actionError.value = ''

    try {
      const result = await getPlanHouseRankings(planId, selectedSort)
      if (active) rankings.value = result
    } catch (error) {
      if (active) {
        rankings.value = null
        loadError.value = error.message || '담은 매물을 불러오지 못했습니다.'
      }
    } finally {
      if (active) loading.value = false
    }
  },
  { immediate: true },
)

function todayForDateInput() {
  const today = new Date()
  const year = today.getFullYear()
  const month = String(today.getMonth() + 1).padStart(2, '0')
  const day = String(today.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function withUnit(value, unit) {
  return value == null ? '—' : `${value}${unit}`
}

function actionLabel(item) {
  const status = item.latestAnalysis?.status

  if (item.nextAction === 'VIEW_ANALYSIS' && (status === 'PENDING' || status === 'RUNNING')) {
    return 'AI 정리 진행 상태 보기'
  }

  return actionLabels[item.nextAction]
}

async function runAction(item, event) {
  if (pendingHouseId.value != null) return

  pendingHouseId.value = item.planHouseId
  actionError.value = ''

  try {
    switch (item.nextAction) {
      case 'RECORD_VISIT': {
        const visitedOn = new FormData(event.currentTarget).get('visitedOn')
        const { id } = await createVisit(item.planHouseId, visitedOn)
        await router.push({ name: 'visit-record', params: { visitId: String(id) } })
        break
      }
      case 'ANALYZE': {
        const visitId = item.latestVisit?.id
        if (visitId == null) throw new Error('분석할 방문 기록이 없습니다.')

        const { analysisId } = await requestAnalysis(visitId)
        await router.push({ name: 'ai-review', params: { analysisId: String(analysisId) } })
        break
      }
      case 'VIEW_ANALYSIS': {
        const analysisId = item.latestAnalysis?.id
        if (analysisId == null) throw new Error('조회할 AI 정리 기록이 없습니다.')

        await router.push({ name: 'ai-review', params: { analysisId: String(analysisId) } })
        break
      }
      case 'REVISIT': {
        const visitId = item.latestVisit?.id
        if (visitId == null) throw new Error('확인할 방문 기록이 없습니다.')

        await router.push({ name: 'visit-record', params: { visitId: String(visitId) } })
        break
      }
    }
  } catch (error) {
    actionError.value = error.message || '요청을 처리하지 못했습니다.'
  } finally {
    pendingHouseId.value = null
  }
}
</script>

<template>
  <section class="comparison" aria-labelledby="comparison-title">
    <div class="comparison-header">
      <h2 id="comparison-title">담은 매물 비교</h2>

      <label>
        정렬
        <select v-model="sort">
          <option value="RECOMMEND">추천순</option>
          <option value="RECENT">최근 담은 순</option>
        </select>
      </label>
    </div>

    <p v-if="loading" role="status">담은 매물을 불러오는 중입니다.</p>

    <div v-else-if="loadError">
      <p class="error" role="alert">{{ loadError }}</p>
      <button type="button" class="btn" @click="retryKey++">다시 불러오기</button>
    </div>

    <p v-else-if="!rankings?.items.length" class="muted">
      담은 매물이 없습니다. 아래 목록에서 비교할 매물을 담아보세요.
    </p>

    <template v-else>
      <p
        v-if="rankings.items.some(item => item.provisional && item.latestVisit)"
        class="muted"
      >
        잠정 평가 매물은 추천 순위에서 제외됩니다.
        충족률 기준은 {{ rankings.provisionalThreshold }}%입니다.
      </p>

      <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>

      <div class="comparison-list">
        <article v-for="item in rankings.items" :key="item.planHouseId" class="house-card">
          <div class="house-heading">
            <h3>
              <span v-if="item.house.label">{{ item.house.label }} · </span>
              {{ item.house.title }}
            </h3>
            <span v-if="item.rank != null" class="chip">{{ item.rank }}위</span>
          </div>

          <p class="muted">
            보증금 {{ withUnit(item.house.deposit, '만 원') }} ·
            월세 {{ withUnit(item.house.monthlyRent, '만 원') }} ·
            면적 {{ withUnit(item.house.area, '㎡') }} ·
            역 도보 {{ withUnit(item.house.stationWalkMin, '분') }}
          </p>

          <div class="house-status">
            <span class="chip">{{ stages[item.stage] ?? item.stage }}</span>
            <span v-if="item.provisional && item.latestVisit" class="chip">잠정 평가</span>
            <span v-if="item.latestAnalysis?.needsReanalysis" class="chip">재정리 필요</span>
          </div>

          <dl class="score-grid">
            <div>
              <dt>종합 점수</dt>
              <dd>{{ item.totalScore == null ? '점수 없음' : `${item.totalScore}점` }}</dd>
            </div>
            <div>
              <dt>충족률</dt>
              <dd>{{ withUnit(item.fillRate, '%') }}</dd>
            </div>
            <div v-for="(label, key) in categories" :key="key">
              <dt>{{ label }}</dt>
              <dd>{{ withUnit(item.categoryScores?.[key], '점') }}</dd>
            </div>
          </dl>

          <p v-if="item.latestVisit" class="muted">
            최근 방문 {{ item.latestVisit.visitedOn }} ·
            {{ item.latestVisit.total }}개 중 {{ item.latestVisit.checked }}개 확인
          </p>

          <div v-if="item.latestVisit && item.uncheckedNames?.length" class="unchecked-notice">
            <p><strong>미확인 항목 {{ item.uncheckedNames.length }}개</strong></p>
            <p>{{ item.uncheckedNames.join(', ') }}</p>
            <p v-if="item.provisional && item.fillRate != null && item.fillRate < rankings.provisionalThreshold">
              현재 확인율 {{ item.fillRate }}% · 순위 산정 기준 {{ rankings.provisionalThreshold }}%
            </p>
            <RouterLink
              class="btn"
              :to="{
                name: 'visit-record',
                params: { visitId: String(item.latestVisit.id) },
                query: { filter: 'unchecked' },
              }"
            >
              미확인 항목 확인하기
            </RouterLink>
          </div>

          <p v-if="item.latestAnalysis" class="muted">
            {{ analysisStatuses[item.latestAnalysis.status] ?? item.latestAnalysis.status }}
          </p>

          <form
            v-if="item.nextAction === 'RECORD_VISIT'"
            class="visit-form"
            @submit.prevent="runAction(item, $event)"
          >
            <label>
              방문일
              <input type="date" name="visitedOn" :value="todayForDateInput()" required />
            </label>
            <button type="submit" class="btn" :disabled="pendingHouseId != null">
              {{ pendingHouseId === item.planHouseId ? '방문 생성 중…' : '방문 기록 시작' }}
            </button>
          </form>

          <button
            v-else-if="actionLabel(item) && !(item.nextAction === 'REVISIT' && item.latestVisit && item.uncheckedNames?.length)"
            type="button"
            class="btn"
            :disabled="pendingHouseId != null"
            @click="runAction(item)"
          >
            {{ pendingHouseId === item.planHouseId ? '처리 중…' : actionLabel(item) }}
          </button>
        </article>
      </div>
    </template>
  </section>
</template>

<style scoped>
.comparison-header,
.house-heading,
.house-status,
.visit-form {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.comparison-header,
.house-heading {
  justify-content: space-between;
}

.comparison-header h2,
.house-heading h3 {
  margin: 0;
}

.comparison-list {
  display: grid;
  gap: 12px;
  margin-top: 12px;
}

.house-card {
  padding: 12px;
  border: 1px solid #d9dee5;
  border-radius: 8px;
}

.score-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(80px, 1fr));
  gap: 8px;
  margin: 12px 0;
}

.score-grid dd {
  margin: 4px 0 0;
  font-weight: 600;
}
.unchecked-notice {
  margin: 12px 0;
  padding: 12px;
  background: #f5f7fa;
  border-radius: 8px;
}

.unchecked-notice p {
  margin: 0 0 8px;
}
</style>
