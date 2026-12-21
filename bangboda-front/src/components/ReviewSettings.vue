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
</script>

<template>
  <div>
    <label>
      공개 상태
      <select v-model="filter" :disabled="busy">
        <option v-for="option in filters" :key="option.value" :value="option.value">
          {{ option.label }}{{ result ? ` (${result.counts[option.count]})` : '' }}
        </option>
      </select>
    </label>

    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <p v-if="loading" role="status">방문 기록을 불러오는 중입니다.</p>
    <div v-else-if="loadError">
      <p class="error" role="alert">{{ loadError }}</p>
      <button type="button" class="btn" @click="load">다시 불러오기</button>
    </div>
    <p v-else-if="!result?.items.length">이 상태의 방문 기록이 없습니다.</p>

    <template v-else>
      <article v-for="visit in result.items" :key="visit.visitId" class="review-visit">
        <h3>{{ visit.house.label }} · {{ visit.house.title }}</h3>
        <p>{{ visit.planName }} · {{ visit.visitedOn }}</p>
        <p>{{ states[visit.reviewState] }} · 확인율 {{ visit.fillRate }}%</p>
        <p v-if="visit.review?.comment">{{ visit.review.comment }}</p>

        <form v-if="editing?.visitId === visit.visitId" @submit.prevent="save">
          <fieldset :disabled="busy">
            <legend>공개할 항목</legend>
            <label v-for="item in visit.publishableItems" :key="item.key" class="choice">
              <input v-model="selectedKeys" type="checkbox" :value="item.key" />
              {{ item.name }} {{ item.score }}점
            </label>
            <label class="choice">
              한 줄 코멘트
              <textarea v-model="comment" maxlength="200" rows="2" />
            </label>
          </fieldset>

          <div v-if="preview.length" class="preview">
            <strong>공개 미리보기</strong>
            <ul>
              <li v-for="item in preview" :key="item.key">{{ item.name }} {{ item.score }}점</li>
            </ul>
            <p v-if="comment.trim()">{{ comment.trim() }}</p>
          </div>

          <button type="submit" class="btn primary" :disabled="busy || !preview.length">
            {{ visit.review ? '변경 저장' : '후기 공개' }}
          </button>
          <button type="button" class="btn" :disabled="busy" @click="editing = null">취소</button>
        </form>

        <p v-else-if="visit.reviewState === 'UNAVAILABLE'">AI 정리 완료 후 후기를 공개할 수 있어요.</p>

        <template v-else>
          <button
            type="button"
            class="btn"
            :disabled="busy || !visit.publishableItems.length"
            @click="openEditor(visit)"
          >
            {{ visit.review ? '공개 설정 수정' : '공개하기' }}
          </button>
          <p v-if="!visit.publishableItems.length">공개할 수 있는 점수가 없습니다.</p>
        </template>

        <button
          v-if="visit.review && editing?.visitId !== visit.visitId"
          type="button"
          class="btn danger"
          :disabled="busy"
          @click="unpublish(visit.review.id)"
        >
          비공개로 전환
        </button>
      </article>
    </template>
  </div>
</template>

<style scoped>
.review-visit {
  border-top: 1px solid #d9dee5;
  margin-top: 12px;
  padding-top: 12px;
}
.review-visit h3 { margin: 0 0 4px; font-size: 1rem; }
.choice { display: block; margin: 6px 0; }
.choice textarea { display: block; width: 100%; }
.preview { margin: 8px 0; padding: 8px; background: #f5f7fa; }
</style>
