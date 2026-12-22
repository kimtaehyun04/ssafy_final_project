<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { getAnalysis, requestAnalysis } from '../api/analyses.js'
import { getVisit, updateVisit } from '../api/visits.js'

const props = defineProps({ analysisId: { type: String, required: true } })
const router = useRouter()
const analysis = ref(null)
const error = ref('')
const busy = ref(false)
const loading = ref(false)
const scoreOptions = [1, 2, 3, 4, 5]

let timer
let generation = 0

// 분석이 끝나면 담은 매물 비교(플랜 상세)로 보내려고 방문 기록의 플랜 id를 알아 둠
const planId = ref(null)
const finishing = ref(false) // "정리 끝! 비교 화면으로 이동해요" 잠깐 보여 주기
const elapsed = ref(0)
const isRunning = computed(() => ['PENDING', 'RUNNING'].includes(analysis.value?.status))
let sawRunning = false
let finishTimer
let tick

async function findPlanId(visitId, version) {
  if (planId.value) return planId.value
  try {
    const visit = await getVisit(visitId)
    if (version === generation) planId.value = visit.plan?.id ?? null
  } catch {
    // 못 찾으면 "방문 기록으로" 링크로 대신함
  }
  return planId.value
}

const compareRoute = computed(() => planId.value
  ? { name: 'plan-detail', params: { planId: String(planId.value) }, hash: '#compare' }
  : { name: 'visit-record', params: { visitId: String(analysis.value?.visitId) } })

async function goToCompare(visitId, version) {
  finishing.value = true
  const id = await findPlanId(visitId, version)
  if (version !== generation || !id) { finishing.value = false; return }
  finishTimer = setTimeout(() => {
    if (version === generation) void router.replace(compareRoute.value)
  }, 1200)
}

async function load(id, version) {
  loading.value = true
  error.value = ''
  try {
    const result = await getAnalysis(id)
    if (version !== generation) return
    analysis.value = result
    void findPlanId(result.visitId, version)
    if (['PENDING', 'RUNNING'].includes(result.status)) {
      sawRunning = true
      timer = setTimeout(() => void load(id, version), 2500)
    } else if (result.status === 'COMPLETED' && sawRunning) {
      // 이 화면에서 기다리다 끝난 경우에만 바로 비교 화면으로 이동
      sawRunning = false
      void goToCompare(result.visitId, version)
    }
  } catch (err) {
    if (version === generation) error.value = err.message
  } finally {
    if (version === generation) loading.value = false
  }
}

function refresh() {
  clearTimeout(timer)
  clearTimeout(finishTimer)
  return load(props.analysisId, ++generation)
}

watch(() => props.analysisId, () => {
  analysis.value = null
  busy.value = false
  sawRunning = false
  finishing.value = false
  elapsed.value = 0
  clearInterval(tick)
  tick = setInterval(() => { if (isRunning.value) elapsed.value++ }, 1000)
  void refresh()
}, { immediate: true })

onBeforeUnmount(() => {
  clearTimeout(timer)
  clearTimeout(finishTimer)
  clearInterval(tick)
  generation++
})

async function saveScore(item, select) {
  if (busy.value || analysis.value?.status !== 'COMPLETED') return
  const current = analysis.value
  const id = props.analysisId
  const confirmedScore = select.value === '' ? null : Number(select.value)
  const version = generation
  busy.value = true
  error.value = ''

  try {
    await updateVisit(current.visitId, {
      checklist: [{ key: item.key, confirmedScore }],
    })
    if (version !== generation) return

    // Keep the saved selection visible even if the follow-up read fails.
    item.confirmedScore = confirmedScore
    await load(id, version)
  } catch (err) {
    if (version !== generation) return
    select.value = item.confirmedScore ?? ''
    error.value = err.message
  } finally {
    if (version === generation) busy.value = false
  }
}

async function retryAnalysis() {
  if (busy.value || !analysis.value) return
  const version = generation
  busy.value = true
  error.value = ''
  try {
    const { analysisId } = await requestAnalysis(analysis.value.visitId)
    if (version === generation) {
      await router.replace({ name: 'ai-review', params: { analysisId: String(analysisId) } })
    }
  } catch (err) {
    if (version === generation) error.value = err.message
  } finally {
    if (version === generation) busy.value = false
  }
}
</script>

<template>
  <section class="ai">
    <RouterLink v-if="analysis" :to="compareRoute" class="back">
      ← {{ planId ? '담은 매물 비교로' : '방문 기록으로' }}
    </RouterLink>
    <h1>AI 정리 결과</h1>

    <p v-if="loading && !analysis" class="muted" role="status">분석 상태를 불러오고 있어요.</p>
    <div v-if="error" class="card state" role="alert">
      <div class="grow"><b>결과를 불러오지 못했어요</b><p class="muted">{{ error }}</p></div>
      <button type="button" class="btn" :disabled="busy || loading" @click="refresh">다시 불러오기</button>
    </div>

    <template v-if="analysis">
      <!-- 진행 중 (+ 끝나고 비교 화면으로 넘어가기 직전) -->
      <div v-if="isRunning || finishing" class="card running" role="status">
        <span v-if="!finishing" class="spinner big" aria-hidden="true"></span>
        <span v-else class="check" aria-hidden="true">✓</span>
        <h2>{{ finishing ? '정리가 끝났어요' : analysis.status === 'PENDING' ? '분석을 접수했어요' : 'AI가 방문 기록을 정리하고 있어요' }}</h2>
        <p class="muted">
          {{ finishing ? '담은 매물 비교 화면으로 이동해요.' : '메모와 체크리스트를 읽고 항목별 점수를 매기고 있어요. 보통 10초 안쪽이에요.' }}
        </p>
        <ol class="steps">
          <li :class="analysis.status === 'PENDING' && !finishing ? 'now' : 'done'">방문 기록 접수</li>
          <li :class="finishing ? 'done' : analysis.status === 'RUNNING' ? 'now' : ''">메모·사진 읽고 점수 매기기</li>
          <li :class="finishing ? 'now' : ''">담은 매물 비교로 이동</li>
        </ol>
        <p v-if="!finishing" class="elapsed">{{ elapsed }}초 지났어요 · 이 화면을 떠나도 정리는 계속돼요</p>
      </div>

      <!-- 실패 -->
      <div v-else-if="analysis.status === 'FAILED'" class="card state">
        <span class="icon" aria-hidden="true">!</span>
        <div class="grow">
          <b>AI 정리를 끝내지 못했어요</b>
          <p class="muted" role="alert">{{ analysis.errorMessage || 'AI 정리를 완료하지 못했어요.' }}</p>
        </div>
        <button type="button" class="btn primary" :disabled="busy || loading" @click="retryAnalysis">다시 정리</button>
      </div>

      <template v-else-if="analysis.status === 'COMPLETED'">
        <!-- 요약: 평균 점수 + 메모 -->
        <div class="card summary">
          <div class="avg">
            <b>{{ (() => { const s = analysis.items.map(i => i.finalScore).filter(v => v != null); return s.length ? (s.reduce((a, b) => a + b, 0) / s.length).toFixed(1) : '-' })() }}</b>
            <span>항목 평균</span>
          </div>
          <div class="grow">
            <p class="muted">AI가 메모를 보고 매긴 점수예요. 생각과 다르면 오른쪽 숫자를 눌러 바꾸세요.</p>
            <p class="memo"><span>분석한 메모</span>{{ analysis.memo || '기록한 메모가 없어요.' }}</p>
          </div>
        </div>

        <!-- 항목 표 -->
        <div class="card sheet">
          <table>
            <thead>
              <tr><th class="name">항목</th><th>메모에서 찾은 근거</th><th class="ai-col">AI 점수</th><th class="pick">확정 점수</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in analysis.items" :key="item.key" :class="{ mismatch: item.mismatch }">
                <td class="name">
                  <b>{{ item.name || item.key }}</b>
                  <span v-if="item.mismatch" class="chip warn">다시 확인</span>
                </td>
                <td>
                  <span v-if="item.evidence?.quote || item.evidenceQuote">“{{ item.evidence?.quote || item.evidenceQuote }}”</span>
                  <span v-else class="muted">메모에 관련 내용이 없어요</span>
                  <small v-if="item.note">{{ item.note }}</small>
                  <small v-if="item.mismatch" class="warn-text">체크한 내용과 메모가 달라 보여요.</small>
                </td>
                <td class="ai-col">{{ item.aiScore != null ? `${item.aiScore}점` : '-' }}</td>
                <td class="pick">
                  <div class="seg" role="radiogroup" :aria-label="`${item.name} 확정 점수`">
                    <button v-for="score in scoreOptions" :key="score" type="button" role="radio"
                      :class="{ on: item.finalScore === score }" :aria-checked="item.finalScore === score" :disabled="busy || loading"
                      @click="saveScore(item, { value: item.confirmedScore === score ? '' : String(score) })">{{ score }}</button>
                  </div>
                  <small v-if="item.confirmedScore != null">
                    직접 고침 · <button type="button" class="link" :disabled="busy || loading" @click="saveScore(item, { value: '' })">AI 점수로 되돌리기</button>
                  </small>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <section v-if="analysis.photoFindings?.length" class="card" aria-labelledby="photo-findings-title">
          <h2 id="photo-findings-title">사진에서 확인한 내용</h2>
          <article
            v-for="finding in analysis.photoFindings"
            :key="`${finding.photoId}-${finding.itemKey}`"
          >
            <h3>{{ analysis.items.find(item => item.key === finding.itemKey)?.name || finding.itemKey }}</h3>
            <p>{{ finding.observation }}</p>
            <div v-if="finding.mismatch">
              <strong>사진과 메모의 내용이 달라요</strong>
              <blockquote v-if="finding.memoQuote">{{ finding.memoQuote }}</blockquote>
              <p v-if="finding.reason">{{ finding.reason }}</p>
            </div>
          </article>
        </section>

        <div v-if="analysis.tips?.length" class="card tips">
          <h2>추가로 확인해 보세요</h2>
          <ul>
            <li v-for="(tip, index) in analysis.tips" :key="index">{{ tip }}</li>
          </ul>
        </div>
      </template>
    </template>
  </section>
</template>

<style scoped>
.back { display: inline-block; font-size: 14px; color: var(--faint); text-decoration: none; margin-bottom: 6px; }
.back:hover { color: var(--text); }
h1 { margin-bottom: 16px; }
h2 { font-size: 15px; margin: 0 0 8px; }
.grow { flex: 1; }

.state { display: flex; align-items: center; gap: 14px; padding: 18px 20px; }
.state p { margin: 4px 0 0; }
.icon { display: grid; place-items: center; width: 30px; height: 30px; border-radius: 50%; background: var(--red-soft); color: var(--red); font-weight: 800; flex-shrink: 0; }
.spinner { width: 26px; height: 26px; border: 3px solid var(--line); border-top-color: var(--accent); border-radius: 50%; animation: spin 0.9s linear infinite; flex-shrink: 0; }
@keyframes spin { to { transform: rotate(360deg); } }

.running { display: flex; flex-direction: column; align-items: center; text-align: center; padding: 64px 24px 48px; min-height: 420px; justify-content: center; }
.running h2 { font-size: 20px; margin: 22px 0 8px; }
.running > .muted { margin: 0; font-size: 15px; white-space: nowrap; }
.spinner.big { width: 56px; height: 56px; border-width: 5px; }
.check { width: 56px; height: 56px; border-radius: 50%; background: var(--accent); color: #fff; font-size: 28px; font-weight: 700; display: grid; place-items: center; }
.steps { display: flex; gap: 10px; margin: 28px 0 0; padding: 0; list-style: none; counter-reset: step; flex-wrap: wrap; justify-content: center; }
.steps li { white-space: nowrap; counter-increment: step; display: flex; align-items: center; gap: 8px; padding: 8px 14px; border-radius: 999px; background: var(--fill); color: var(--faint); font-size: 14px; font-weight: 500; }
.steps li::before { content: counter(step); width: 20px; height: 20px; border-radius: 50%; background: var(--border); color: #fff; font-size: 12px; display: grid; place-items: center; }
.steps li.now { background: var(--accent-soft); color: var(--accent); font-weight: 600; }
.steps li.now::before { background: var(--accent); }
.steps li.done { color: var(--text); }
.steps li.done::before { content: '✓'; background: var(--green); }
.elapsed { margin: 22px 0 0; font-size: 13px; color: var(--faint); }

.summary { display: flex; gap: 24px; align-items: center; padding: 18px 22px; }
.avg { text-align: center; min-width: 90px; }
.avg b { display: block; font-size: 38px; color: var(--accent); line-height: 1.1; }
.avg span { font-size: 12px; color: var(--faint); }
.summary p { margin: 0; }
.memo { margin-top: 8px !important; font-size: 14px; color: var(--sub); white-space: pre-wrap; }
.memo span { font-size: 12px; color: var(--faint); margin-right: 8px; }

.sheet { margin-top: 12px; padding: 0; overflow: hidden; }
table { width: 100%; border-collapse: collapse; }
th { padding: 11px 14px; background: var(--bg); border-bottom: 1px solid var(--line); font-size: 13px; font-weight: 500; color: var(--faint); text-align: left; }
td { padding: 14px; border-bottom: 1px solid var(--line); font-size: 14px; vertical-align: middle; }
tbody tr:last-child td { border-bottom: none; }
tr.mismatch td { background: #fffaf3; }
.name { width: 150px; }
.name b { display: block; font-size: 15px; }
.name .chip { margin-top: 4px; }
td small { display: block; margin-top: 3px; font-size: 12px; color: var(--faint); }
.warn-text { color: var(--orange) !important; }
.ai-col { width: 80px; color: var(--sub); }
.pick { width: 230px; }

.seg { display: inline-flex; border: 1px solid var(--line); border-radius: 8px; overflow: hidden; }
.seg button { width: 40px; height: 34px; border: none; background: #fff; font-size: 14px; color: var(--sub); }
.seg button + button { border-left: 1px solid var(--line); }
.seg button:hover:not(:disabled) { background: var(--fill); }
.seg button.on { background: var(--accent); color: #fff; font-weight: 700; }
.link { border: none; background: none; padding: 0; color: var(--accent); font-size: 12px; }

.tips { margin-top: 12px; }
.tips ul { margin: 0; padding-left: 18px; line-height: 1.8; font-size: 14px; }

@media (max-width: 820px) {
  thead { display: none; }
  tr { display: grid; grid-template-columns: 1fr auto; border-bottom: 1px solid var(--line); }
  td { border: none; }
  td:nth-child(2) { grid-column: 1 / -1; padding-top: 0; }
  .ai-col { display: none; }
  .pick { grid-column: 1 / -1; width: auto; padding-top: 0; }
}
.summary { border-top: 3px solid var(--accent-muted); }
.avg b { font-family: var(--serif); }
@media(max-width: 640px) {
  .summary, .state { flex-wrap: wrap; }
  .running { padding: 32px 14px; }
}
</style>
