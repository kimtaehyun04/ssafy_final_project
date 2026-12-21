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
const error = ref('')
const saveState = ref('')
const progress = ref(0)
const checklistFilter = ref('all')
const savedUncheckedKeys = ref(new Set())

const visibleChecklist = computed(() => {
  const items = visit.value?.checklist ?? []
  if (checklistFilter.value === 'all') return items
  return items.filter(item => savedUncheckedKeys.value.has(item.key))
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
  <section>
    <h1>방문 기록</h1>
    <p v-if="loading">방문 기록을 불러오는 중입니다.</p>
    <p v-if="error" role="alert">{{ error }}</p>

    <template v-if="visit">
      <h2>{{ visit.house.label }}. {{ visit.house.title }}</h2>
      <p>{{ visit.plan.name }} · {{ visit.visitedOn }}</p>
      <p>확인한 항목 {{ progress }} / {{ visit.totalCount }}</p>
      <p v-if="visit.needsReanalysis">기록이 변경되어 AI 분석을 다시 할 수 있어요.</p>

      <fieldset :disabled="deleting || startingAnalysis">
        <legend>체크리스트</legend>
        <label>
          표시 항목
          <select v-model="checklistFilter">
            <option value="all">전체 보기</option>
            <option value="unchecked">미확인 항목만 보기</option>
          </select>
        </label>
        <p role="status">저장 기준 미확인 {{ savedUncheckedKeys.size }}개</p>
        <p v-if="checklistFilter === 'unchecked' && !visibleChecklist.length">
          미확인 평가 항목이 없습니다. 전체 보기에서 저장한 항목을 다시 수정할 수 있어요.
        </p>

        <div v-for="item in visibleChecklist" :key="item.key">
          <label>
            {{ item.name }}
            <select :value="item.observation ?? ''" @change="setObservation(item, $event.target.value)">
              <option value="">미확인</option>
              <option v-if="item.infoOnly" value="CHECKED">확인 완료</option>
              <template v-else>
                <option v-for="option in observations" :key="option.value" :value="option.value">
                  {{ option.label }}
                </option>
              </template>
            </select>
          </label>
        </div>

        <label>
          방문 메모
          <textarea :value="visit.memo ?? ''" rows="5" @input="setMemo($event.target.value)" />
        </label>
      </fieldset>

      <VisitPhotos
        :key="visit.id"
        :visit-id="visit.id"
        :photos="visit.photos ?? []"
        :disabled="deleting || startingAnalysis"
        @busy="photoBusy = $event"
        @changed="updatePhotos"
      />

      <p role="status">{{ saveState }}</p>
      <button
        v-if="visit.latestAnalysis"
        type="button"
        :disabled="deleting || startingAnalysis"
        @click="openAnalysis(visit.latestAnalysis.id)"
      >
        {{ ['PENDING', 'RUNNING'].includes(visit.latestAnalysis.status) ? '분석 진행 상태 보기' : 'AI 정리 결과 보기' }}
      </button>
      <button
        v-if="!visit.latestAnalysis || ((visit.needsReanalysis || photosChanged || visit.photos?.some(photo => photo.aiConsent)) && visit.latestAnalysis.status === 'COMPLETED')"
        type="button"
        :disabled="deleting || startingAnalysis || photoBusy"
        @click="startAnalysis"
      >
        {{ startingAnalysis ? '분석 접수 중' : visit.latestAnalysis ? '다시 정리' : 'AI로 정리하기' }}
      </button>
      <button type="button" :disabled="deleting || startingAnalysis" @click="save">저장</button>
      <button type="button" :disabled="deleting || startingAnalysis || photoBusy" @click="removeVisit">삭제</button>
    </template>
  </section>
</template>
