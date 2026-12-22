<script setup>
import { computed, ref, watch } from 'vue'
import { getHouseReviews } from '../api/reviews.js'

const props = defineProps({ houseId: { type: String, required: true } })
const sort = ref('LATEST')
const retry = ref(0)
const result = ref(null)
const loading = ref(true)
const error = ref('')

watch(
  [() => props.houseId, sort, retry],
  async ([houseId, selectedSort], _previous, onCleanup) => {
    let active = true
    onCleanup(() => { active = false })
    loading.value = true
    error.value = ''
    try {
      const data = await getHouseReviews(houseId, selectedSort)
      if (active) result.value = data
    } catch (err) {
      if (active) error.value = err.message || '공개 후기를 불러오지 못했어요.'
    } finally {
      if (active) loading.value = false
    }
  },
  { immediate: true },
)

// 화면 표시용: 후기 하나의 평균 점수, 전체 평균
const avgOf = review => review.ratings.reduce((a, r) => a + r.score, 0) / (review.ratings.length || 1)
const overall = computed(() => {
  const items = result.value?.items ?? []
  return items.length ? items.reduce((a, r) => a + avgOf(r), 0) / items.length : null
})
const showAll = ref(false)
const shown = computed(() => (showAll.value ? result.value?.items : result.value?.items.slice(0, 3)) ?? [])
const tone = score => (score >= 4 ? 'good' : score < 3 ? 'bad' : 'mid')
</script>
<template>
  <section class="card" aria-labelledby="house-reviews-title">
    <div class="head">
      <h2 id="house-reviews-title">공개 후기</h2>
      <span v-if="overall != null" class="total">평균 <b :class="tone(overall)">{{ overall.toFixed(1) }}</b> · {{ result.items.length }}개</span>
      <button v-if="result?.items.length" type="button" class="sort" @click="sort = sort === 'LATEST' ? 'ON_SITE' : 'LATEST'">
        {{ sort === 'LATEST' ? '최신순' : '현장 작성 먼저' }} ▾
      </button>
    </div>

    <p v-if="loading && !result" class="muted" role="status">후기를 불러오는 중…</p>
    <div v-else-if="error" class="state">
      <p class="error" role="alert">{{ error }}</p>
      <button type="button" class="btn" @click="retry++">다시 불러오기</button>
    </div>
    <p v-else-if="!result?.items.length" class="muted">아직 공개 후기가 없어요.</p>

    <template v-else>
      <ul class="list">
        <li v-for="review in shown" :key="review.id" class="review" :title="review.ratings.map(r => `${r.itemName} ${r.score}점`).join(' · ')">
          <b class="score" :class="tone(avgOf(review))">{{ avgOf(review).toFixed(1) }}</b>
          <p class="comment" :class="{ none: !review.comment }">{{ review.comment || review.ratings.map(r => `${r.itemName} ${r.score}점`).join(' · ') }}</p>
          <span class="date">{{ review.visitedMonth.replace('-', '.') }}{{ review.onSite ? ' · 현장' : '' }}{{ review.mine ? ' · 내 후기' : '' }}</span>
        </li>
      </ul>
      <button v-if="result.items.length > 3" type="button" class="more" @click="showAll = !showAll">
        {{ showAll ? '접기' : `후기 ${result.items.length - 3}개 더 보기` }}
      </button>
    </template>
  </section>
</template>

<style scoped>
.head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 8px; }
h2 { font-size: 18px; margin: 0; }
.total { font-size: 14px; color: var(--sub); }
.total b { font-size: 15px; }
.sort { margin-left: auto; border: none; background: none; font-size: 13px; color: var(--sub); padding: 4px; }
.sort:hover { color: var(--text); }
.state { display: flex; align-items: center; gap: 12px; }

.list { margin: 0; padding: 0; list-style: none; }
.review { display: flex; align-items: center; gap: 14px; padding: 12px 0; border-top: 1px solid var(--line); }
.score { flex: none; width: 40px; height: 28px; border-radius: 6px; display: grid; place-items: center; font-size: 14px; font-variant-numeric: tabular-nums; }
.score.good { background: var(--accent-soft); color: var(--accent); }
.score.mid { background: var(--fill); color: var(--sub); }
.score.bad { background: var(--red-soft); color: var(--red); }
.comment { flex: 1; margin: 0; font-size: 15px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.comment.none { color: var(--sub); font-size: 14px; }
.date { flex: none; font-size: 13px; color: var(--faint); white-space: nowrap; }
.total .good { color: var(--accent); } .total .mid { color: var(--text); } .total .bad { color: var(--red); }

.more { margin-top: 2px; border: none; background: none; padding: 8px 0 0; font-size: 14px; font-weight: 600; color: var(--accent); }
</style>
