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

<script>
import { wonText as money } from '../utils/format.js'
// ---- 화면 표시용 도우미 (동작 로직과 무관) ----
// 순위 API의 금액은 원 단위로 옴 → wonText: 60000000 → "6,000만원"
function pyeong(area) {
  return area == null ? '' : `${(area / 3.3058).toFixed(1)}평`
}
// 여러 매물 중 가장 좋은 값인지 (낮을수록 좋은 건 low=true). 값이 2개 이상일 때만 표시
function isBest(items, pick, item, low = false) {
  const values = items.map(pick).filter(v => v != null)
  if (values.length < 2) return false
  const best = low ? Math.min(...values) : Math.max(...values)
  return pick(item) === best && values.some(v => v !== best)
}
</script>

<template>
  <section class="comparison" aria-labelledby="comparison-title">
    <div class="comparison-header">
      <h2 id="comparison-title">담은 매물 비교 <span v-if="rankings?.items.length" class="count">{{ rankings.items.length }}곳</span></h2>

      <label class="sort">
        정렬
        <select v-model="sort">
          <option value="RECOMMEND">추천순</option>
          <option value="RECENT">최근 담은 순</option>
        </select>
      </label>
    </div>

    <p v-if="loading" role="status" class="muted">담은 매물을 불러오는 중입니다.</p>

    <div v-else-if="loadError">
      <p class="error" role="alert">{{ loadError }}</p>
      <button type="button" class="btn" @click="retryKey++">다시 불러오기</button>
    </div>

    <p v-else-if="!rankings?.items.length" class="empty muted">
      담은 매물이 없습니다. 아래 목록에서 비교할 매물을 담아보세요.
    </p>

    <template v-else>
      <p class="hint muted">
        <span class="best-mark">파란 글씨</span>는 담은 매물 중 가장 좋은 값이에요.
        <template v-if="rankings.items.some(item => item.provisional && item.latestVisit)">
          체크 확인율이 {{ rankings.provisionalThreshold }}% 미만이면 잠정 평가라 순위에서 빠져요.
        </template>
      </p>
      <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>

      <!-- 매물 = 열, 비교 항목 = 행. 매물이 많으면 옆으로 스크롤 -->
      <div class="table-wrap">
        <table :style="{ '--cols': rankings.items.length }">
          <thead>
            <tr>
              <th class="row-head"></th>
              <th v-for="item in rankings.items" :key="item.planHouseId" class="house" :class="{ top: item.rank === 1 }">
                <div class="rank">
                  <span v-if="item.rank != null" class="rank-badge" :class="{ first: item.rank === 1 }">{{ item.rank }}위</span>
                  <span v-else-if="item.provisional && item.latestVisit" class="rank-badge none" :title="`체크 확인율이 ${rankings.provisionalThreshold}% 이상이면 순위에 들어가요`">
                    순위 대기 · 체크 {{ item.fillRate ?? 0 }}% (기준 {{ rankings.provisionalThreshold }}%)
                  </span>
                  <span v-else class="rank-badge none">방문하면 순위가 생겨요</span>
                </div>
                <div class="title">
                  <span class="label">{{ item.house.label }}</span>
                  <RouterLink v-if="item.house.id != null" :to="{ name: 'house-detail', params: { houseId: String(item.house.id) }, query: { planId } }" class="name">
                    {{ item.house.title }}
                  </RouterLink>
                  <span v-else class="name">{{ item.house.title }}</span>
                </div>
                <div class="status">
                  <span class="chip" :class="{ ok: item.stage === 'ANALYZED' }">{{ stages[item.stage] ?? item.stage }}</span>
                  <span v-if="item.provisional && item.latestVisit" class="chip warn">잠정 평가</span>
                  <span v-if="item.latestAnalysis?.needsReanalysis" class="chip warn">재정리 필요</span>
                  <span v-if="item.latestAnalysis?.status === 'FAILED'" class="chip bad">AI 정리 실패</span>
                </div>
              </th>
            </tr>
          </thead>

          <tbody>
            <!-- 집 정보 -->
            <tr class="group"><th :colspan="rankings.items.length + 1">집 정보</th></tr>
            <tr>
              <th class="row-head">보증금</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.house.deposit, item, true) }">{{ money(item.house.deposit) }}</td>
            </tr>
            <tr>
              <th class="row-head">월세</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.house.monthlyRent, item, true) }">{{ money(item.house.monthlyRent) }}</td>
            </tr>
            <tr>
              <th class="row-head">면적</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.house.area, item) }">
                {{ withUnit(item.house.area, '㎡') }} <small>{{ pyeong(item.house.area) }}</small>
              </td>
            </tr>
            <tr>
              <th class="row-head">역까지 도보</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.house.stationWalkMin, item, true) }">{{ withUnit(item.house.stationWalkMin, '분') }}</td>
            </tr>

            <!-- 점수 -->
            <tr class="group"><th :colspan="rankings.items.length + 1">방문 점수 <small>(100점 만점)</small></th></tr>
            <tr class="total">
              <th class="row-head">종합 점수</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.totalScore, item) }">
                <template v-if="item.totalScore != null">
                  <b>{{ item.totalScore }}</b>점
                  <span class="bar"><i :style="{ width: `${item.totalScore}%` }"></i></span>
                </template>
                <span v-else class="none">방문하면 생겨요</span>
              </td>
            </tr>
            <tr v-for="(label, key) in categories" :key="key">
              <th class="row-head">{{ label }}</th>
              <td v-for="item in rankings.items" :key="item.planHouseId"
                :class="{ best: isBest(rankings.items, i => i.categoryScores?.[key], item) }">
                <template v-if="item.categoryScores?.[key] != null">
                  {{ item.categoryScores[key] }}
                  <span class="bar thin"><i :style="{ width: `${item.categoryScores[key]}%` }"></i></span>
                </template>
                <span v-else class="none">—</span>
              </td>
            </tr>
            <tr>
              <th class="row-head">체크 확인</th>
              <td v-for="item in rankings.items" :key="item.planHouseId">
                <template v-if="item.latestVisit">
                  {{ item.latestVisit.checked }} / {{ item.latestVisit.total }}
                  <small>({{ withUnit(item.fillRate, '%') }})</small>
                  <div v-if="item.uncheckedNames?.length" class="unchecked">
                    <span :title="item.uncheckedNames.join(', ')">미확인 {{ item.uncheckedNames.length }}개</span>
                    <RouterLink :to="{ name: 'visit-record', params: { visitId: String(item.latestVisit.id) }, query: { filter: 'unchecked' } }">
                      확인하기
                    </RouterLink>
                  </div>
                  <small class="date">{{ item.latestVisit.visitedOn }} 방문</small>
                </template>
                <span v-else class="none">방문 전</span>
              </td>
            </tr>

            <!-- 다음 할 일 -->
            <tr class="actions">
              <th class="row-head">다음 할 일</th>
              <td v-for="item in rankings.items" :key="item.planHouseId">
                <form v-if="item.nextAction === 'RECORD_VISIT'" class="visit-form" @submit.prevent="runAction(item, $event)">
                  <input type="date" name="visitedOn" :value="todayForDateInput()" required aria-label="방문일" />
                  <button type="submit" class="btn primary" :disabled="pendingHouseId != null">
                    {{ pendingHouseId === item.planHouseId ? '만드는 중…' : '방문 기록 시작' }}
                  </button>
                </form>
                <button
                  v-else-if="actionLabel(item) && !(item.nextAction === 'REVISIT' && item.latestVisit && item.uncheckedNames?.length)"
                  type="button"
                  class="btn"
                  :class="{ primary: item.nextAction === 'ANALYZE' }"
                  :disabled="pendingHouseId != null"
                  @click="runAction(item)"
                >
                  {{ pendingHouseId === item.planHouseId ? '처리 중…' : actionLabel(item) }}
                </button>
                <!-- 미확인 항목이 남은 매물: 빈칸 대신 바로 확인하러 가는 버튼 -->
                <RouterLink
                  v-else-if="item.latestVisit && item.uncheckedNames?.length"
                  class="btn primary"
                  :to="{ name: 'visit-record', params: { visitId: String(item.latestVisit.id) }, query: { filter: 'unchecked' } }"
                >
                  미확인 {{ item.uncheckedNames.length }}개 확인하기
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </section>
</template>

<style scoped>
.comparison-header { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.comparison-header h2 { margin: 0; font-size: 20px; }
.count { font-size: 15px; font-weight: 400; color: var(--faint); margin-left: 4px; }
.sort { display: flex; align-items: center; gap: 8px; font-size: 14px; color: var(--sub); }
.empty { padding: 24px 0; text-align: center; }
.hint { margin: 10px 0 12px; font-size: 13px; }
.best-mark { color: var(--accent); font-weight: 700; }

.table-wrap { overflow-x: auto; border: 1px solid var(--line); border-radius: 10px; }
table { width: 100%; min-width: calc(140px + var(--cols) * 200px); border-collapse: collapse; table-layout: fixed; }
th, td { padding: 10px 14px; text-align: left; vertical-align: middle; border-bottom: 1px solid var(--line); font-size: 14px; }
td + td, th.house + th.house { border-left: 1px solid var(--line); }

/* 왼쪽 행 이름: 옆으로 스크롤해도 고정 */
.row-head { position: sticky; left: 0; z-index: 1; width: 140px; background: var(--bg); color: var(--sub); font-weight: 500; border-right: 1px solid var(--line); }

/* 위 매물 머리 */
th.house { padding: 14px; background: #fff; border-bottom: 1px solid var(--line); font-weight: 400; }
th.house.top { background: var(--accent-soft); }
.rank-badge { display: inline-block; font-size: 12px; font-weight: 700; padding: 2px 8px; border-radius: 999px; background: var(--fill); color: var(--sub); }
.rank-badge.first { background: var(--accent); color: #fff; }
.rank-badge.none { font-weight: 500; color: var(--sub); background: var(--fill); }
.title { display: flex; align-items: center; gap: 6px; margin: 8px 0; }
.label { display: inline-grid; place-items: center; width: 22px; height: 22px; border-radius: 5px; background: var(--text); color: #fff; font-size: 12px; font-weight: 700; flex-shrink: 0; }
.name { font-size: 16px; font-weight: 700; text-decoration: none; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.name:hover { color: var(--accent); }
.status { display: flex; flex-wrap: wrap; gap: 4px; }

/* 묶음 제목 줄 */
tr.group th { position: sticky; left: 0; background: var(--fill); font-size: 12px; font-weight: 700; color: var(--faint); padding: 6px 14px; }
tr.group small { font-weight: 400; }

td small { color: var(--faint); font-size: 12px; }
td.best { color: var(--accent); font-weight: 700; }
.none { color: var(--border); font-size: 13px; }

/* 점수 막대 */
.bar { display: block; height: 6px; margin-top: 6px; background: var(--fill); border-radius: 999px; overflow: hidden; }
.bar.thin { height: 4px; }
.bar i { display: block; height: 100%; background: var(--accent-muted); border-radius: 999px; }
td.best .bar i { background: var(--accent); }
tr.total td b { font-size: 22px; }

.unchecked { display: flex; gap: 8px; align-items: center; margin-top: 4px; font-size: 13px; color: var(--orange); }
.unchecked a { color: var(--accent); }
.date { display: block; margin-top: 2px; }

tr.actions td { padding: 12px 14px; border-bottom: none; }
tr.actions th { border-bottom: none; }
tr.actions .btn { width: 100%; text-align: center; padding: 10px; }
.visit-form { display: flex; flex-direction: column; gap: 6px; }
.visit-form input { width: 100%; }
</style>
