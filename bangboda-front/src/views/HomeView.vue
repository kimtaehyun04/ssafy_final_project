<script setup>
// 와이어프레임: home = 매물 찾기 (API #5) - 로그인 없이 볼 수 있음
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { searchHouses } from '../api/houses.js'
import { HOUSING_TYPES } from '../utils/format.js'
import HouseCard from '../components/HouseCard.vue'
import HouseMap from '../components/HouseMap.vue'

const router = useRouter()

// 검색 조건 (빈 칸 = 상관없음)
const filters = reactive({
  keyword: '',
  depositMax: '',
  rentMax: '',
  types: [],             // 체크한 주택 유형들 → 서버엔 "ROW_HOUSE,OFFICETEL"
  areaMin: '',
  walkMinMax: '',        // 상세 필터
  excludeLowFloor: false,
  recentMonths: '',
  hasReview: false,
  sort: 'RENT',
})
const showDetail = ref(false) // 상세 필터 열기/닫기
const area = ref(null)        // 지도 영역 검색 중이면 { swLat, ... }, 아니면 null

const result = ref({ totalCount: 0, page: 1, size: 10, items: [] })
const loading = ref(false)
const error = ref('')

const SORTS = { RENT: '월세 낮은 순', DEPOSIT: '보증금 낮은 순', STATION: '역에서 가까운 순', AREA: '넓은 순', LATEST: '최근 등록 순' }

// 실제 검색: page쪽을 불러옴
async function load(page = 1) {
  loading.value = true
  error.value = ''
  try {
    result.value = await searchHouses({
      keyword: filters.keyword.trim(),
      depositMax: filters.depositMax,
      rentMax: filters.rentMax,
      housingType: filters.types.join(','),
      areaMin: filters.areaMin,
      walkMinMax: filters.walkMinMax,
      excludeLowFloor: filters.excludeLowFloor || null, // false면 안 보냄
      recentMonths: filters.recentMonths,
      hasReview: filters.hasReview || null,
      sort: filters.sort,
      ...(area.value ?? {}), // 지도 영역 검색 중이면 네모 좌표 4개도 같이
      page,
      size: 10,
    })
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(() => load())

// "검색" 버튼: 지도 영역 검색은 풀고 1쪽부터
function onSearch() {
  area.value = null
  load(1)
}

// 지도의 "이 지역에서 다시 검색"
function onSearchArea(box) {
  area.value = box
  load(1)
}

// 전체 쪽 수: 24개, 10개씩 → 3쪽
const totalPages = () => Math.max(1, Math.ceil(result.value.totalCount / result.value.size))
</script>

<template>
  <section>
    <h1>매물 찾기</h1>

    <!-- 검색 조건 -->
    <form class="card filters" @submit.prevent="onSearch">
      <div class="row">
        <input v-model="filters.keyword" placeholder="지역·역 이름 (예: 역삼)" class="grow" />
        <span class="unit-input"><input v-model="filters.depositMax" type="number" min="0" placeholder="보증금 최대" /><em>만원</em></span>
        <span class="unit-input"><input v-model="filters.rentMax" type="number" min="0" placeholder="월세 최대" /><em>만원</em></span>
        <span class="unit-input"><input v-model="filters.areaMin" type="number" min="0" placeholder="최소 면적" /><em>㎡</em></span>
      </div>
      <div class="row">
        <label v-for="(name, key) in HOUSING_TYPES" :key="key" class="check toggle">
          <input v-model="filters.types" type="checkbox" :value="key" /> {{ name }}
        </label>
        <button type="button" class="link" @click="showDetail = !showDetail">상세 필터 {{ showDetail ? '▲' : '▼' }}</button>
      </div>

      <!-- 상세 필터 (WBS 5.3) -->
      <div v-if="showDetail" class="row">
        <select v-model="filters.walkMinMax">
          <option value="">역 거리 상관없음</option>
          <option value="5">역 도보 5분 이내</option>
          <option value="10">역 도보 10분 이내</option>
          <option value="15">역 도보 15분 이내</option>
        </select>
        <select v-model="filters.recentMonths">
          <option value="">등록 시기 상관없음</option>
          <option value="1">최근 1개월 등록</option>
          <option value="3">최근 3개월 등록</option>
        </select>
        <label class="check"><input v-model="filters.excludeLowFloor" type="checkbox" /> 1층·반지하 제외</label>
        <label class="check"><input v-model="filters.hasReview" type="checkbox" /> 후기 있는 매물만</label>
      </div>

      <div class="between">
        <select v-model="filters.sort" @change="load(1)">
          <option v-for="(name, key) in SORTS" :key="key" :value="key">{{ name }}</option>
        </select>
        <button type="submit" class="btn primary">검색</button>
      </div>
    </form>

    <!-- 왼쪽 목록 + 오른쪽 지도(스크롤해도 따라옴) -->
    <div class="results">
    <!-- 지도 (핀 = 이번 쪽 매물) -->
    <HouseMap class="side-map" :houses="result.items" @search-area="onSearchArea" @select="(id) => router.push(`/houses/${id}`)" />

    <div class="list" :aria-busy="loading">
    <!-- 결과 목록 -->
    <div class="between result-head">
      <p>
        조건에 맞는 매물 <b>{{ result.totalCount.toLocaleString() }}곳</b>
        <span v-if="area" class="chip">지도 영역 안 <button class="link" @click="onSearch">✕</button></span>
      </p>
      <p class="muted">시연용 가상 매물이에요. 가격은 역삼동 시세를 참고했어요.</p>
    </div>

    <p v-if="loading" class="muted">불러오는 중...</p>
    <p v-else-if="error" class="error">{{ error }}</p>
    <p v-else-if="result.items.length === 0" class="muted">조건에 맞는 매물이 없어요. 조건을 조금 넓혀 보세요.</p>
    <template v-else>
      <HouseCard v-for="h in result.items" :key="h.id" :house="h" />

      <!-- 쪽 넘기기 -->
      <div class="row pager">
        <button class="btn" :disabled="result.page <= 1" @click="load(result.page - 1)">이전</button>
        <span>{{ result.page }} / {{ totalPages() }}</span>
        <button class="btn" :disabled="result.page >= totalPages()" @click="load(result.page + 1)">다음</button>
      </div>
    </template>
    </div>
    </div>
  </section>
</template>

<style scoped>
.filters { display: flex; flex-direction: column; gap: 10px; margin-bottom: 20px; }
.filters .unit-input { width: 160px; }
.grow { flex: 1; min-width: 180px; }
.check { display: flex; gap: 6px; align-items: center; font-size: 14px; cursor: pointer; }
/* 유형 고르기: 체크박스 대신 눌리는 칩 */
.toggle { padding: 7px 14px; border: 1px solid #d1d6db; border-radius: 999px; background: #fff; font-weight: 500; }
.toggle input { position: absolute; opacity: 0; pointer-events: none; }
.toggle:has(input:checked) { background: var(--blue-soft); border-color: var(--blue); color: var(--blue); font-weight: 700; }
.toggle:has(input:focus-visible) { box-shadow: 0 0 0 3px rgba(47, 111, 237, 0.2); }
.link { background: none; border: none; color: var(--blue); font-size: 14px; font-weight: 600; padding: 0 6px; }
.result-head { margin: 0 0 4px; }
.result-head p { margin: 0; }
/* 목록과 지도를 나란히: 지도가 덩그러니 위에 있지 않고 목록 옆에 붙어 따라옴 */
.results { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.15fr); gap: 20px; align-items: start; margin-top: 8px; }
.list { min-width: 0; grid-column: 1; grid-row: 1; display: flex; flex-direction: column; gap: 10px; }
.list :deep(.card + .card) { margin-top: 0; }
.side-map { grid-column: 2; grid-row: 1; position: sticky; top: 76px; border: 1px solid var(--line); border-radius: 12px; overflow: hidden; background: #fff; }
.side-map :deep(.map) { height: calc(100vh - 100px); min-height: 420px; border-radius: 0; }
@media (max-width: 900px) {
  .results { grid-template-columns: minmax(0, 1fr); }
  .side-map { grid-column: 1; position: relative; top: auto; }
  .side-map :deep(.map) { height: 320px; min-height: 0; }
  .list { grid-row: 2; }
}
.pager { justify-content: center; margin-top: 16px; }
</style>
