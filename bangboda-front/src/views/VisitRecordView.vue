<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'

import VisitPhotos from '../components/VisitPhotos.vue'
import { requestAnalysis } from '../api/analyses.js'
import { deleteVisit, getVisit, updateVisit } from '../api/visits.js'

const props = defineProps({ visitId: { type: String, required: true } })
const router = useRouter()
const route = useRoute()

const visit = ref(null)
const loading = ref(false)
const deleting = ref(false)
const startingAnalysis = ref(false)
const photoBusy = ref(false)
const photosChanged = ref(false)
const canReanalyze = computed(() => visit.value?.latestAnalysis?.status === 'COMPLETED'
  && (visit.value.needsReanalysis || photosChanged.value || visit.value.photos?.some(photo => photo.aiConsent)))
const error = ref('')
const saveState = ref('')
const progress = ref(0)
const checklistFilter = ref('all')
const savedUncheckedKeys = ref(new Set())

// 미확인 보기: 탭을 연 순간의 미확인 목록을 그대로 보여 줌
// (체크하자마자 목록에서 사라지면 잘못 누른 걸 다시 확인하기 어려워서)
const uncheckedSnapshot = ref(null)
const visibleChecklist = computed(() => {
  const items = visit.value?.checklist ?? []
  if (checklistFilter.value === 'all') return items
  const keys = uncheckedSnapshot.value ?? savedUncheckedKeys.value
  return items.filter(item => keys.has(item.key))
})
watch([checklistFilter, () => visit.value], () => {
  uncheckedSnapshot.value = checklistFilter.value === 'unchecked' ? new Set(savedUncheckedKeys.value) : null
})

watch([() => props.visitId, () => route.query.filter], ([, filter]) => {
  checklistFilter.value = filter === 'unchecked' ? 'unchecked' : 'all'
}, { immediate: true })

const observations = [
  { value: 'GOOD', label: '좋음' },
  { value: 'SO_SO', label: '보통' },
  { value: 'BAD', label: '나쁨' },
]

let timer
let inFlight
let loadVersion = 0
let pending = {}

function countChecked(items) {
  return items.filter(item => !item.infoOnly && item.observation != null).length
}

watch(() => props.visitId, async id => {
  const version = ++loadVersion
  loading.value = true
  visit.value = null
  photoBusy.value = false
  photosChanged.value = false
  error.value = ''
  saveState.value = ''
  try {
    const result = await getVisit(id)
    if (version !== loadVersion) return
    visit.value = result
    progress.value = countChecked(result.checklist)
    savedUncheckedKeys.value = new Set(
      result.checklist.filter(item => !item.infoOnly && item.observation == null).map(item => item.key),
    )
  } catch (err) {
    if (version === loadVersion) error.value = err.message
  } finally {
    if (version === loadVersion) loading.value = false
  }
}, { immediate: true })

function queueSave() {
  saveState.value = '저장 대기 중'
  clearTimeout(timer)
  timer = setTimeout(() => void save(), 1000)
}

function setObservation(item, value) {
  item.observation = value || null
  const changes = pending.checklist ?? new Map()
  changes.set(item.key, { key: item.key, observation: item.observation })
  pending.checklist = changes
  progress.value = countChecked(visit.value.checklist)
  queueSave()
}

function setMemo(value) {
  visit.value.memo = value
  pending.memo = value
  queueSave()
}

async function save() {
  clearTimeout(timer)
  while (inFlight) {
    const saved = await inFlight
    if (!saved) return false
  }
  if (!visit.value || deleting.value || Object.keys(pending).length === 0) return true

  const current = visit.value
  const batch = pending
  pending = {}
  const payload = { ...batch }
  if (batch.checklist) payload.checklist = [...batch.checklist.values()]

  saveState.value = '저장 중'
  error.value = ''
  const activeSave = (async () => {
    try {
      const result = await updateVisit(current.id, payload)
      current.updatedAt = result.updatedAt
      current.needsReanalysis = result.needsReanalysis

      if (batch.checklist) {
        for (const item of current.checklist) {
          const change = batch.checklist.get(item.key)
          if (!change || item.infoOnly) continue
          if (change.observation == null) {
            savedUncheckedKeys.value.add(item.key)
          } else {
            savedUncheckedKeys.value.delete(item.key)
          }
        }
      }
      saveState.value = Object.keys(pending).length ? '저장 대기 중' : '저장됨'
      return true
    } catch (err) {
      const latest = pending
      pending = { ...batch, ...latest }
      if (batch.checklist && latest.checklist) {
        pending.checklist = new Map([...batch.checklist, ...latest.checklist])
      }
      saveState.value = '저장 실패'
      error.value = err.message
      return false
    }
  })()

  inFlight = activeSave
  try {
    return await activeSave
  } finally {
    if (inFlight === activeSave) inFlight = undefined
  }
}

async function saveBeforeNavigation() {
  while (inFlight || Object.keys(pending).length > 0) {
    if (!(await save())) return false
  }
  return true
}

function openAnalysis(analysisId) {
  return router.push({
    name: 'ai-review',
    params: { analysisId: String(analysisId) },
  })
}

async function startAnalysis() {
  if (!visit.value || startingAnalysis.value || deleting.value || photoBusy.value) return

  const current = visit.value
  startingAnalysis.value = true
  try {
    if (!(await saveBeforeNavigation()) || current !== visit.value) return
    const { analysisId, status } = await requestAnalysis(current.id)
    if (current !== visit.value) return
    current.latestAnalysis = { id: analysisId, status }
    photosChanged.value = false
    await openAnalysis(analysisId)
  } catch (err) {
    if (current === visit.value) error.value = err.message
  } finally {
    startingAnalysis.value = false
  }
}

onBeforeRouteLeave(saveBeforeNavigation)
onBeforeRouteUpdate(saveBeforeNavigation)
onBeforeUnmount(() => {
  clearTimeout(timer)
  loadVersion++
})

function updatePhotos(photos) {
  if (!visit.value) return
  visit.value.photos = photos
  photosChanged.value = true
}

async function removeVisit() {
  if (photoBusy.value) return
  if (!visit.value || !window.confirm('이 방문 기록을 삭제할까요?')) return
  const current = visit.value
  deleting.value = true
  clearTimeout(timer)
  try {
    if (inFlight) await inFlight
    await deleteVisit(current.id)
    pending = {}
    visit.value = null
    await router.push({ name: 'plan-detail', params: { planId: current.plan.id } })
  } catch (err) {
    error.value = err.message
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <section class="visit">
    <p v-if="loading" class="muted">방문 기록을 불러오는 중입니다.</p>
    <p v-if="error" class="error-box" role="alert">{{ error }}</p>

    <div v-if="visit" class="layout">
      <!-- 왼쪽: 요약 · 메모 · 버튼 (스크롤해도 따라옴) -->
      <aside class="card side">
        <p class="muted meta">{{ visit.plan.name }} · {{ visit.visitedOn }} 방문</p>
        <h1><span class="label">{{ visit.house.label }}</span>{{ visit.house.title }}</h1>

        <div class="ring" :style="{ '--p': `${(progress / Math.max(1, visit.totalCount)) * 100}%` }">
          <div><b>{{ progress }}/{{ visit.totalCount }}</b><span>확인</span></div>
        </div>
        <div class="counts">
          <div><b>{{ visit.checklist.filter(i => i.observation === 'GOOD').length }}</b>좋음</div>
          <div><b>{{ visit.checklist.filter(i => i.observation === 'SO_SO').length }}</b>보통</div>
          <div><b>{{ visit.checklist.filter(i => i.observation === 'BAD').length }}</b>나쁨</div>
          <div class="warn"><b>{{ visit.checklist.filter(i => i.observation == null).length }}</b>미확인</div>
        </div>
        <p v-if="visit.needsReanalysis" class="notice">기록이 바뀌었어요. AI 정리를 다시 하면 반영돼요.</p>

        <label class="memo">
          <span>방문 메모</span>
          <textarea :value="visit.memo ?? ''" rows="5" :disabled="deleting || startingAnalysis"
            placeholder="예) 창문 열면 큰길 차 소리가 들림, 욕실 실리콘에 곰팡이 조금"
            @input="setMemo($event.target.value)" />
        </label>
        <p class="muted state" role="status">{{ saveState || 'AI가 이 메모를 읽고 점수를 매겨요.' }}</p>

        <div class="buttons">
          <button
            v-if="!visit.latestAnalysis || canReanalyze"
            type="button" class="btn primary" :disabled="deleting || startingAnalysis || photoBusy" @click="startAnalysis"
          >
            {{ startingAnalysis ? '분석 접수 중' : visit.latestAnalysis ? '다시 정리' : 'AI로 정리하기' }}
          </button>
          <button
            v-if="visit.latestAnalysis"
            type="button" class="btn"
            :class="{ primary: !canReanalyze }"
            :disabled="deleting || startingAnalysis" @click="openAnalysis(visit.latestAnalysis.id)"
          >
            {{ ['PENDING', 'RUNNING'].includes(visit.latestAnalysis.status) ? '분석 진행 상태 보기' : 'AI 정리 결과 보기' }}
          </button>
          <button type="button" class="btn" :disabled="deleting || startingAnalysis" @click="save">저장</button>
          <button type="button" class="delete" :disabled="deleting || startingAnalysis || photoBusy" @click="removeVisit">방문 기록 삭제</button>
        </div>
      </aside>

      <!-- 오른쪽 체크리스트 표. 선택한 상태를 다시 누르면 미확인으로 돌아갑니다. -->
      <fieldset class="card sheet" :disabled="deleting || startingAnalysis">
        <div class="sheet-head">
          <h2>체크리스트</h2>
          <div class="tabs" role="tablist">
            <button type="button" role="tab" :aria-selected="checklistFilter === 'all'" :class="{ on: checklistFilter === 'all' }" @click="checklistFilter = 'all'">
              전체 {{ visit.checklist.length }}
            </button>
            <button type="button" role="tab" :aria-selected="checklistFilter === 'unchecked'" :class="{ on: checklistFilter === 'unchecked' }" @click="checklistFilter = 'unchecked'">
              미확인 {{ savedUncheckedKeys.size }}
            </button>
          </div>
        </div>

        <table>
          <thead>
            <tr><th class="left">항목</th><th v-for="option in observations" :key="option.value">{{ option.label }}</th></tr>
          </thead>
          <tbody>
            <tr v-for="item in visibleChecklist" :key="item.key" :class="{ unchecked: item.observation == null }">
              <td class="left">
                <span class="dot" :class="{ on: item.observation != null }" aria-hidden="true"></span>
                <span class="item-name">{{ item.name }}</span>
              </td>
              <td v-if="item.infoOnly" colspan="3">
                <button type="button" role="checkbox" class="check" :class="{ on: item.observation === 'CHECKED' }"
                  :aria-checked="item.observation === 'CHECKED'"
                  @click="setObservation(item, item.observation === 'CHECKED' ? '' : 'CHECKED')">
                  {{ item.observation === 'CHECKED' ? '✓ 확인했어요' : '확인했으면 눌러 주세요' }}
                </button>
              </td>
              <template v-else>
                <td v-for="option in observations" :key="option.value">
                  <button type="button" role="radio" class="radio" :class="{ on: item.observation === option.value }"
                    :aria-checked="item.observation === option.value" :aria-label="`${item.name} ${option.label}`"
                    @click="setObservation(item, option.value)"></button>
                </td>
              </template>
            </tr>
          </tbody>
        </table>
        <p v-if="checklistFilter === 'unchecked' && !visibleChecklist.length" class="empty">모든 항목을 확인했어요.</p>
      </fieldset>
      <div class="card visit-photo-card">
        <VisitPhotos
          :key="visit.id"
          :visit-id="visit.id"
          :photos="visit.photos ?? []"
          :disabled="deleting || startingAnalysis"
          @busy="photoBusy = $event"
          @changed="updatePhotos"
        />
      </div>
    </div>
  </section>
</template>

<style scoped>
.visit-photo-card { grid-column: 1 / -1; }
.error-box { padding: 10px 14px; background: var(--red-soft); color: var(--red); border-radius: 8px; }
.layout { display: grid; grid-template-columns: 300px minmax(0,1fr); gap: 20px; align-items: start; }
.card + .card { margin-top: 0; }

/* 왼쪽 요약 */
.side { position: sticky; top: 76px; padding: 20px; }
.meta { margin: 0 0 4px; }
.side h1 { margin: 0 0 18px; font-size: 21px; display: flex; align-items: center; gap: 8px; }
.label { display: inline-grid; place-items: center; width: 26px; height: 26px; border-radius: 6px; background: var(--accent-soft); color: var(--accent); font-size: 14px; flex-shrink: 0; }
.ring { width: 120px; height: 120px; margin: 0 auto 14px; border-radius: 50%; display: grid; place-items: center;
  background: conic-gradient(var(--accent) 0 var(--p), var(--fill) 0); }
.ring > div { width: 96px; height: 96px; border-radius: 50%; background: #fff; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.ring b { font-size: 24px; }
.ring span { font-size: 12px; color: var(--faint); }
.counts { display: grid; grid-template-columns: repeat(4, 1fr); border: 1px solid var(--line); border-radius: 8px; }
.counts div { text-align: center; padding: 8px 0; font-size: 12px; color: var(--faint); }
.counts div + div { border-left: 1px solid var(--line); }
.counts b { display: block; font-size: 17px; color: var(--text); }
.counts .warn b { color: var(--orange); }
.notice { margin: 12px 0 0; padding: 8px 10px; background: var(--orange-soft); color: var(--orange); border-radius: 8px; font-size: 13px; }

.memo { display: flex; flex-direction: column; gap: 6px; margin-top: 18px; font-size: 14px; font-weight: 700; }
.memo textarea { width: 100%; padding: 10px; border: 1px solid var(--border); border-radius: 8px; font: inherit; font-weight: 400; line-height: 1.55; resize: vertical; }
.memo textarea:focus { outline: none; border-color: var(--accent); }
.state { margin: 4px 0 0; font-size: 12px; }

.buttons { display: flex; flex-direction: column; gap: 8px; margin-top: 14px; }
.buttons .btn { width: 100%; padding: 11px; font-size: 15px; font-weight: 600; text-align: center; }
.delete { border: none; background: none; color: var(--faint); font-size: 13px; padding: 4px; }
.delete:hover { color: var(--red); }

/* 오른쪽 표 */
.sheet { margin: 0; padding: 0; min-inline-size: 0; overflow: hidden; }
.sheet-head { display: flex; flex-wrap: wrap; gap: 10px; justify-content: space-between; align-items: center; padding: 12px 20px; border-bottom: 1px solid var(--line); }
h2 { margin: 0; font-size: 16px; }
.tabs { display: flex; gap: 4px; }
.tabs button { border: none; background: none; padding: 6px 12px; border-radius: 6px; font-size: 14px; color: var(--faint); }
.tabs button:focus:not(:focus-visible) { outline: none; }
.tabs button.on { background: var(--accent-soft); color: var(--accent); font-weight: 700; }

table { width: 100%; border-collapse: collapse; }
th { padding: 11px 12px; background: var(--bg); border-bottom: 1px solid var(--line); font-size: 14px; font-weight: 600; color: var(--sub); width: 96px; }
td { padding: 13px 12px; border-bottom: 1px solid var(--line); text-align: center; }
th.left, td.left { width: auto; text-align: left; padding-left: 20px; }
td.left { font-size: 16px; font-weight: 500; color: var(--text); }
.dot { display: inline-block; width: 7px; height: 7px; border-radius: 50%; background: #f0a040; margin-right: 10px; vertical-align: 2px; }
.dot.on { visibility: hidden; }
tbody tr:hover td { background: var(--accent-soft); }
tbody tr:last-child td { border-bottom: none; }

/* 동그라미 선택 버튼 */
.radio { width: 26px; height: 26px; padding: 0; border-radius: 50%; border: 2px solid var(--border); background: #fff; vertical-align: middle; transition: border 0.12s; }
.radio:hover { border-color: var(--accent); }
.radio.on { border: 8px solid var(--accent); }
.check { padding: 6px 14px; border: 1px solid var(--border); border-radius: 999px; background: #fff; font-size: 13px; color: var(--sub); }
.check.on { border-color: var(--accent); background: var(--accent); color: #fff; font-weight: 700; }
.empty { margin: 0; padding: 28px 0; text-align: center; color: var(--faint); }

@media (max-width: 820px) {
  .layout { grid-template-columns: 1fr; }
  .side { position: static; }
  th { width: 64px; }
}
@media(max-width: 640px) {
  .sheet { overflow-x: auto; }
  table { min-width: 420px; }
  .sheet-head { padding: 12px 0; }
  td.left { font-size: 14px; }
}
</style>
