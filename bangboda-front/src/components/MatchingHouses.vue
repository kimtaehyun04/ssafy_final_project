<script setup>
// 플랜 상세에 넣는 "이 플랜 조건에 맞는 매물" 목록 (API #15, 담기 #16, 빼기 #17)
// 사용법: <MatchingHouses :plan-id="planId" @changed="담은 목록 새로고침" />
import { onMounted, ref } from 'vue'
import { getMatchingHouses, removeHouse, saveHouse } from '../api/plans.js'
import HouseCard from './HouseCard.vue'

const props = defineProps({ planId: { type: [String, Number], required: true } })
const emit = defineEmits(['changed']) // 담거나 빼면 부모(플랜 상세)에게 알림

const result = ref({ totalCount: 0, page: 1, size: 10, items: [] })
const sort = ref('RENT')
const error = ref('')
const busyId = ref(null) // 지금 담기/빼기 중인 매물 번호 (그 버튼만 잠금)

async function load(page = 1) {
  error.value = ''
  try {
    result.value = await getMatchingHouses(props.planId, { sort: sort.value, page, size: 10 })
  } catch (e) {
    error.value = e.message
  }
}
onMounted(() => load())

async function toggle(h) {
  busyId.value = h.id
  try {
    if (h.saved) await removeHouse(props.planId, h.id)
    else await saveHouse(props.planId, h.id)
    await load(result.value.page) // 담김·라벨 새로고침
    emit('changed')
  } catch (e) {
    alert(e.message)
  } finally {
    busyId.value = null
  }
}

const totalPages = () => Math.max(1, Math.ceil(result.value.totalCount / result.value.size))
</script>

<template>
  <div>
    <div class="between">
      <h2>이 플랜 조건에 맞는 매물 <span class="muted">{{ result.totalCount }}곳</span></h2>
      <select v-model="sort" @change="load(1)">
        <option value="RENT">월세 낮은 순</option>
        <option value="DEPOSIT">보증금 낮은 순</option>
        <option value="STATION">역에서 가까운 순</option>
        <option value="AREA">넓은 순</option>
        <option value="LATEST">최신 계약 순</option>
      </select>
    </div>
    <p v-if="error" class="error">{{ error }}</p>

    <HouseCard v-for="h in result.items" :key="h.id" :house="h">
      <!-- 카드 오른쪽 버튼 자리(slot)에 담기/빼기 -->
      <button class="btn" :class="h.saved ? 'danger' : 'primary'" :disabled="busyId === h.id" @click="toggle(h)">
        {{ h.saved ? '빼기' : '+ 담기' }}
      </button>
    </HouseCard>

    <div v-if="result.totalCount > result.size" class="row pager">
      <button class="btn" :disabled="result.page <= 1" @click="load(result.page - 1)">이전</button>
      <span>{{ result.page }} / {{ totalPages() }}</span>
      <button class="btn" :disabled="result.page >= totalPages()" @click="load(result.page + 1)">다음</button>
    </div>
  </div>
</template>

<style scoped>
h2 { font-size: 16px; }
.pager { justify-content: center; margin-top: 12px; }
</style>
