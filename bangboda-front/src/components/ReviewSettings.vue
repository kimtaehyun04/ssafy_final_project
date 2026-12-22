<script setup>
import { computed, ref, watch } from 'vue'
import { getMyReviewVisits, publishReview, updateReview, unpublishReview } from '../api/reviews.js'

const emit = defineEmits(['changed'])
const filter = ref('ALL')
const result = ref(null)
const editing = ref(null)
const selectedKeys = ref([])
const comment = ref('')
const loading = ref(false)
const busy = ref(false)
const loadError = ref('')
const actionError = ref('')
let loadVersion = 0

const filters = [
  { value: 'ALL', label: '전체', count: 'all' },
  { value: 'PUBLIC', label: '공개', count: 'public' },
  { value: 'PRIVATE', label: '비공개', count: 'private' },
  { value: 'UNAVAILABLE', label: '공개 불가', count: 'unavailable' },
]
const states = { PUBLIC: '공개', PRIVATE: '비공개', UNAVAILABLE: '공개 불가' }
const preview = computed(() =>
  editing.value?.publishableItems.filter(item => selectedKeys.value.includes(item.key)) ?? [],
)

async function load() {
  const version = ++loadVersion
  loading.value = true
  loadError.value = ''
  try {
    const data = await getMyReviewVisits(filter.value)
    if (version === loadVersion) result.value = data
  } catch (err) {
    if (version === loadVersion) loadError.value = err.message
  } finally {
    if (version === loadVersion) loading.value = false
  }
}

watch(filter, () => {
  editing.value = null
  actionError.value = ''
  void load()
}, { immediate: true })

function openEditor(visit) {
  editing.value = visit
  selectedKeys.value = visit.publishableItems
    .filter(item => visit.review?.publishedKeys.includes(item.key))
    .map(item => item.key)
  comment.value = visit.review?.comment ?? ''
  actionError.value = ''
}

async function changeReview(action) {
  if (busy.value) return
  busy.value = true
  actionError.value = ''
  try {
    await action()
    editing.value = null
    emit('changed')
    await load()
  } catch (err) {
    actionError.value = err.message
  } finally {
    busy.value = false
  }
}

function save() {
  const visit = editing.value
  if (!visit || selectedKeys.value.length === 0) return

  const body = { publishedKeys: selectedKeys.value, comment: comment.value.trim() }
  return changeReview(() => visit.review
    ? updateReview(visit.review.id, body)
    : publishReview({ visitId: visit.visitId, ...body }))
}

function unpublish(reviewId) {
  if (!window.confirm('이 후기를 비공개로 돌릴까요? 방문 기록은 유지됩니다.')) return
  return changeReview(() => unpublishReview(reviewId))
}

// 화면 표시용
const shortDate = d => (d ? d.slice(5).replace('-', '.') : '')
function toggleAll(visit) {
  selectedKeys.value = selectedKeys.value.length === visit.publishableItems.length
    ? [] : visit.publishableItems.map(item => item.key)
}
</script>

<template>
  <div class="rs">
    <div class="tabs" role="tablist" aria-label="공개 상태">
      <button v-for="option in filters" :key="option.value" type="button" role="tab"
        :aria-selected="filter === option.value" :class="{ on: filter === option.value }"
        :disabled="busy" @click="filter = option.value">
        {{ option.label }} <span v-if="result">{{ result.counts[option.count] }}</span>
      </button>
    </div>

    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <p v-if="loading && !result" class="muted" role="status">방문 기록을 불러오는 중…</p>
    <div v-else-if="loadError" class="state">
      <p class="error" role="alert">{{ loadError }}</p>
      <button type="button" class="btn" @click="load">다시 불러오기</button>
    </div>
    <p v-else-if="!result?.items.length" class="muted empty">이 상태의 방문 기록이 없어요.</p>

    <ul v-else class="list">
      <li v-for="visit in result.items" :key="visit.visitId" class="item" :class="{ open: editing?.visitId === visit.visitId }">
        <div class="row">
          <span class="label">{{ visit.house.label }}</span>
          <div class="info">
            <p class="title">
              {{ visit.house.title }}
              <span class="state-chip" :class="visit.reviewState.toLowerCase()">{{ states[visit.reviewState] }}</span>
            </p>
            <p class="sub">
              {{ visit.planName }} · {{ shortDate(visit.visitedOn) }} 방문 · 확인 {{ visit.fillRate }}%
              <template v-if="visit.review?.comment"> · “{{ visit.review.comment }}”</template>
            </p>
          </div>

          <div v-if="editing?.visitId !== visit.visitId" class="actions">
            <span v-if="visit.reviewState === 'UNAVAILABLE'" class="hint">AI 정리 후 공개 가능</span>
            <span v-else-if="!visit.publishableItems.length" class="hint">공개할 점수 없음</span>
            <template v-else-if="visit.review">
              <button type="button" class="btn sm" :disabled="busy" @click="openEditor(visit)">수정</button>
              <button type="button" class="text-btn" :disabled="busy" @click="unpublish(visit.review.id)">비공개로</button>
            </template>
            <button v-else type="button" class="btn sm primary" :disabled="busy" @click="openEditor(visit)">공개하기</button>
          </div>
        </div>

        <!-- 공개 설정 펼침 -->
        <form v-if="editing?.visitId === visit.visitId" class="editor" @submit.prevent="save">
          <div class="editor-head">
            <b>공개할 항목</b>
            <span class="muted">{{ selectedKeys.length }}개 선택</span>
            <button type="button" class="text-btn link" :disabled="busy" @click="toggleAll(visit)">
              {{ selectedKeys.length === visit.publishableItems.length ? '모두 해제' : '모두 선택' }}
            </button>
          </div>
          <div class="pills">
            <label v-for="item in visit.publishableItems" :key="item.key" class="pill" :class="{ on: selectedKeys.includes(item.key) }">
              <input v-model="selectedKeys" type="checkbox" :value="item.key" :disabled="busy" />
              {{ item.name }} <b>{{ item.score }}</b>
            </label>
          </div>
          <input v-model="comment" class="comment" type="text" maxlength="200" :disabled="busy"
            placeholder="한 줄 코멘트 (선택, 200자까지)" />
          <div class="editor-actions">
            <button type="button" class="btn" :disabled="busy" @click="editing = null">취소</button>
            <button type="submit" class="btn primary" :disabled="busy || !preview.length">
              {{ visit.review ? '변경 저장' : '후기 공개' }}
            </button>
          </div>
        </form>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.tabs { display: inline-flex; padding: 3px; border-radius: 9px; background: var(--fill); margin-bottom: 10px; }
.tabs button { border: none; background: none; padding: 6px 12px; border-radius: 7px; font-size: 13px; font-weight: 600; color: var(--sub); white-space: nowrap; }
.tabs button span { margin-left: 2px; color: var(--faint); font-weight: 500; }
.tabs button.on { background: #fff; color: var(--text); box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08); }
.tabs button.on span { color: var(--accent); }
.state { display: flex; align-items: center; gap: 12px; }
.empty { padding: 16px 0; }

.list { margin: 0; padding: 0; list-style: none; }
.item { border-top: 1px solid var(--line); }
.row { display: flex; align-items: center; gap: 12px; padding: 12px 0; }
.label { flex: none; width: 28px; height: 28px; border-radius: 7px; background: var(--fill); display: grid; place-items: center; font-size: 13px; font-weight: 700; color: var(--sub); }
.info { flex: 1; min-width: 0; }
.title { margin: 0; font-size: 15px; font-weight: 600; display: flex; align-items: center; gap: 8px; white-space: nowrap; }
.sub { margin: 2px 0 0; font-size: 13px; color: var(--sub); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.state-chip { padding: 1px 8px; border-radius: 999px; font-size: 12px; font-weight: 600; }
.state-chip.public { background: var(--accent-soft); color: var(--accent); }
.state-chip.private { background: var(--fill); color: var(--sub); }
.state-chip.unavailable { background: var(--fill); color: var(--faint); }
.actions { flex: none; display: flex; align-items: center; gap: 8px; }
.hint { font-size: 13px; color: var(--faint); white-space: nowrap; }
.btn.sm { padding: 6px 12px; font-size: 13px; }

.editor { margin: 0 0 14px 40px; padding: 14px 16px; border-radius: 10px; background: var(--bg); border: 1px solid var(--line); }
.editor-head { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; font-size: 14px; }
.editor-head .muted { font-size: 13px; }
.text-btn.link { margin-left: auto; color: var(--accent); text-decoration: none; }
.pills { display: flex; flex-wrap: wrap; gap: 6px; }
.pill { display: inline-flex; align-items: center; gap: 5px; padding: 5px 12px; border: 1px solid var(--line); border-radius: 999px; background: #fff; font-size: 13px; color: var(--sub); cursor: pointer; white-space: nowrap; user-select: none; }
.pill input { position: absolute; opacity: 0; width: 0; height: 0; }
.pill:hover { border-color: var(--border); }
.pill.on { border-color: var(--accent); background: var(--accent-soft); color: var(--accent); font-weight: 600; }
.pill:focus-within { outline: 2px solid var(--accent); outline-offset: 1px; }
.comment { width: 100%; margin-top: 12px; box-sizing: border-box; }
.editor-actions { display: flex; justify-content: flex-end; gap: 6px; margin-top: 12px; }
</style>
