<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRouter } from 'vue-router'

import { deleteVisit, getVisit, updateVisit } from '../api/visits.js'

const props = defineProps({ visitId: { type: String, required: true } })
const router = useRouter()

const visit = ref(null)
const loading = ref(false)
const deleting = ref(false)
const error = ref('')
const saveState = ref('')
const progress = ref(0)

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
  error.value = ''
  saveState.value = ''
  try {
    const result = await getVisit(id)
    if (version !== loadVersion) return
    visit.value = result
    progress.value = countChecked(result.checklist)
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

onBeforeRouteLeave(saveBeforeNavigation)
onBeforeRouteUpdate(saveBeforeNavigation)
onBeforeUnmount(() => {
  clearTimeout(timer)
  loadVersion++
})

async function removeVisit() {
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

      <fieldset :disabled="deleting">
        <legend>체크리스트</legend>
        <div v-for="item in visit.checklist" :key="item.key">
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

      <p role="status">{{ saveState }}</p>
      <button type="button" :disabled="deleting" @click="save">저장</button>
      <button type="button" :disabled="deleting" @click="removeVisit">삭제</button>
    </template>
  </section>
</template>
