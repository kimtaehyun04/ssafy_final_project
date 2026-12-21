<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { getAnalysis, requestAnalysis } from '../api/analyses.js'
import { updateVisit } from '../api/visits.js'

const props = defineProps({ analysisId: { type: String, required: true } })
const router = useRouter()
const analysis = ref(null)
const error = ref('')
const busy = ref(false)
const loading = ref(false)
const scoreOptions = [1, 2, 3, 4, 5]

let timer
let generation = 0

async function load(id, version) {
  loading.value = true
  error.value = ''
  try {
    const result = await getAnalysis(id)
    if (version !== generation) return
    analysis.value = result
    if (['PENDING', 'RUNNING'].includes(result.status)) {
      timer = setTimeout(() => void load(id, version), 2500)
    }
  } catch (err) {
    if (version === generation) error.value = err.message
  } finally {
    if (version === generation) loading.value = false
  }
}

function refresh() {
  clearTimeout(timer)
  return load(props.analysisId, ++generation)
}

watch(() => props.analysisId, () => {
  analysis.value = null
  busy.value = false
  void refresh()
}, { immediate: true })

onBeforeUnmount(() => {
  clearTimeout(timer)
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
  <section>
    <h1>AI 정리 결과</h1>
    <p v-if="loading && !analysis" role="status">분석 상태를 불러오고 있어요.</p>
    <div v-if="error" role="alert">
      <p>{{ error }}</p>
      <button type="button" :disabled="busy || loading" @click="refresh">결과 다시 불러오기</button>
    </div>

    <template v-if="analysis">
      <RouterLink :to="{ name: 'visit-record', params: { visitId: String(analysis.visitId) } }">
        방문 기록으로 돌아가기
      </RouterLink>

      <p v-if="analysis.status === 'PENDING'" role="status">분석을 접수했어요.</p>
      <p v-else-if="analysis.status === 'RUNNING'" role="status">AI가 방문 기록을 정리하고 있어요.</p>
      <div v-else-if="analysis.status === 'FAILED'">
        <p role="alert">{{ analysis.errorMessage || 'AI 정리를 완료하지 못했어요.' }}</p>
        <button type="button" :disabled="busy || loading" @click="retryAnalysis">다시 정리</button>
      </div>

      <template v-else-if="analysis.status === 'COMPLETED'">
        <h2>분석에 사용한 메모</h2>
        <p class="memo">{{ analysis.memo || '기록한 메모가 없어요.' }}</p>
        <h2>항목별 점수</h2>
        <article v-for="item in analysis.items" :key="item.key">
          <h3>{{ item.name || item.key }}</h3>
          <p>AI 제안 점수 {{ item.aiScore ?? '미확인' }} · 최종 점수 {{ item.finalScore ?? '미확인' }}</p>
          <blockquote v-if="item.evidence?.quote || item.evidenceQuote">
            {{ item.evidence?.quote || item.evidenceQuote }}
          </blockquote>
          <p v-if="item.note">{{ item.note }}</p>
          <p v-if="item.mismatch">체크한 상태와 메모를 다시 확인해 보세요.</p>
          <label>
            확정 점수
            <select
              :value="item.confirmedScore ?? ''"
              :disabled="busy || loading"
              @change="saveScore(item, $event.target)"
            >
              <option value="">자동 점수 적용</option>
              <option v-for="score in scoreOptions" :key="score" :value="score">{{ score }}점</option>
            </select>
          </label>
        </article>

        <section v-if="analysis.photoFindings?.length" aria-labelledby="photo-findings-title">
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

        <template v-if="analysis.tips?.length">
          <h2>추가 확인 안내</h2>
          <ul>
            <li v-for="(tip, index) in analysis.tips" :key="index">{{ tip }}</li>
          </ul>
        </template>
      </template>
    </template>
  </section>
</template>

<style scoped>
.memo {
  white-space: pre-wrap;
}

article {
  margin-block: 1rem;
  padding-block: 0.75rem;
  border-top: 1px solid #ddd;
}
</style>
