<script setup>
import { ref, watch } from 'vue'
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
</script>

<template>
  <section class="card" aria-labelledby="house-reviews-title">
    <div class="between">
      <h2 id="house-reviews-title">공개 후기</h2>
      <label>
        정렬
        <select v-model="sort">
          <option value="LATEST">최신순</option>
          <option value="ON_SITE">현장 작성 우선</option>
        </select>
      </label>
    </div>

    <p v-if="loading" role="status">후기를 불러오는 중입니다.</p>
    <div v-else-if="error">
      <p class="error" role="alert">{{ error }}</p>
      <button type="button" class="btn" @click="retry++">다시 불러오기</button>
    </div>
    <p v-else-if="!result?.items.length" class="muted">아직 공개 후기가 없어요.</p>

    <template v-else>
      <div v-if="result.conflicts.length" class="conflict">
        <h3>후기마다 평가가 달라요</h3>
        <ul>
          <li v-for="item in result.conflicts" :key="item.itemKey">
            {{ item.itemName }} {{ item.scores[0] }}~{{ item.scores[1] }}점
          </li>
        </ul>
      </div>

      <article v-for="review in result.items" :key="review.id" class="review">
        <div class="row">
          <span>{{ review.visitedMonth }} 방문</span>
          <span v-if="review.onSite" class="chip">현장 작성</span>
          <span v-if="review.mine" class="chip">내 후기</span>
        </div>
        <ul>
          <li v-for="rating in review.ratings" :key="rating.itemKey">
            {{ rating.itemName }} {{ rating.score }}점
          </li>
        </ul>
        <p v-if="review.comment">{{ review.comment }}</p>
      </article>
    </template>
  </section>
</template>

<style scoped>
h2 { font-size: 16px; margin: 0; }
h3 { font-size: 15px; margin: 0; }
.conflict { margin-top: 12px; padding: 12px; border-radius: 8px; background: #fff4d8; }
.review { border-top: 1px solid #d9dee5; margin-top: 12px; padding-top: 12px; }
ul { padding-inline-start: 20px; margin: 8px 0; }
</style>
