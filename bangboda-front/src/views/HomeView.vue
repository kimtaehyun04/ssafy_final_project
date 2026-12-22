<script setup>
// 와이어프레임: home = 매물 찾기 (API #5) - 로그인 없이 볼 수 있음
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { searchHouses } from '../api/houses.js'
import { HOUSING_TYPES } from '../utils/format.js'
import HouseCard from '../components/HouseCard.vue'
import RoomCover from '../components/RoomCover.vue'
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
const mapUnavailable = ref(false)
const showDetail = ref(false) // 상세 필터 열기/닫기
const area = ref(null)        // 지도 영역 검색 중이면 { swLat, ... }, 아니면 null

const result = ref({ totalCount: 0, page: 1, size: 10, items: [] })
const loading = ref(false)
const error = ref('')
const validationError = ref(false)

const SORTS = { RENT: '월세 낮은 순', DEPOSIT: '보증금 낮은 순', STATION: '역에서 가까운 순', AREA: '넓은 순', LATEST: '최신 계약 순' }

// 실제 검색: page쪽을 불러옴
async function load(page = 1) {
  loading.value = true
  error.value = ''
  validationError.value = false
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
    validationError.value = e.status === 400 || e.status === 422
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

function retry() {
  mapUnavailable.value = false
  load(result.value.page)
}

// 전체 쪽 수: 24개, 10개씩 → 3쪽
const totalPages = () => Math.max(1, Math.ceil(result.value.totalCount / result.value.size))
</script>

<template>
  <section>
    <RoomCover />
    <form class="filters" @submit.prevent="onSearch">
      <div class="fields">
        <label class="grow limit">지역·역 이름<input type="search" aria-label="지역 또는 역 이름" v-model="filters.keyword" placeholder="예: 역삼역" /></label>
        <label class="limit">보증금 최대<span class="unit-input"><input v-model="filters.depositMax" type="number" min="0" aria-label="최대 보증금(만원)" placeholder="무관" /><em>만원</em></span></label>
        <label class="limit">월세 최대<span class="unit-input"><input v-model="filters.rentMax" type="number" min="0" aria-label="최대 월세(만원)" placeholder="무관" /><em>만원</em></span></label>
        <label class="limit">최소 면적<span class="unit-input"><input v-model="filters.areaMin" type="number" min="0" aria-label="최소 면적(제곱미터)" placeholder="무관" /><em>㎡</em></span></label>
        <button type="submit" class="btn primary">검색 <span aria-hidden="true">→</span></button>
      </div>
      <div class="row">
        <label v-for="(name, key) in HOUSING_TYPES" :key="key" class="check toggle">
          <input v-model="filters.types" type="checkbox" :value="key" /> {{ name }}
        </label>
        <button type="button" class="link" :aria-expanded="showDetail" @click="showDetail = !showDetail">상세 조건　{{ showDetail ? '−' : '+' }}</button>
      </div>

      <!-- 상세 필터 (WBS 5.3) -->
      <div v-if="showDetail" class="row">
        <select aria-label="역 거리" v-model="filters.walkMinMax">
          <option value="">역 거리 상관없음</option>
          <option value="5">역 도보 5분 이내</option>
          <option value="10">역 도보 10분 이내</option>
          <option value="15">역 도보 15분 이내</option>
        </select>
        <select aria-label="계약 시기" v-model="filters.recentMonths">
          <option value="">계약 시기 상관없음</option>
          <option value="1">최근 1개월 계약</option>
          <option value="3">최근 3개월 계약</option>
        </select>
        <label class="check"><input v-model="filters.excludeLowFloor" type="checkbox" /> 1층·반지하 제외</label>
        <label class="check"><input v-model="filters.hasReview" type="checkbox" /> 후기 있는 매물만</label>
      </div>
    </form>
    <div class="result-head between">
      <h2>검색 결과 <small v-if="!loading && !error">{{ result.totalCount.toLocaleString() }}곳</small></h2>
      <button v-if="area" class="chip clear" @click="onSearch">지도 영역 해제 ×</button>
      <select aria-label="매물 정렬" v-model="filters.sort" @change="load(1)">
        <option v-for="(name, key) in SORTS" :key="key" :value="key">{{ name }}</option>
      </select>
    </div>
    <div class="results" :class="{ listOnly: mapUnavailable }">
      <div class="results-list" aria-live="polite">
        <p v-if="mapUnavailable && !error" class="source">지도를 불러올 수 없어 목록으로 표시합니다.</p>
        <p v-if="loading" class="muted">불러오는 중...</p>
        <p v-else-if="validationError" role="alert" class="error">{{ error }}</p>
        <div v-else-if="error" class="unavailable" role="alert">
          <p>{{ mapUnavailable ? '매물과 지도를 불러오지 못했어요.' : '매물 정보를 불러오지 못했어요.' }}</p>
          <button type="button" @click="retry">다시 불러오기 <span aria-hidden="true">↻</span></button>
        </div>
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
      <HouseMap v-if="!mapUnavailable" @unavailable="mapUnavailable = true" :houses="result.items" @search-area="onSearchArea" @select="(id) => router.push(`/houses/${id}`)" />
    </div>
    <p class="credit">국토교통부 전월세 실거래가 기준</p>
  </section>
</template>

<style scoped>
.filters { padding: clamp(28px, 3vw, 54px) 0 28px; border-bottom: 1px solid var(--text); }
.fields { display: grid; grid-template-columns: 1.7fr repeat(3, 1fr) .65fr; gap: clamp(18px, 3vw, 50px); }
.limit { display: grid; gap: 6px; min-width: 0; font-size: 14px; font-weight: 500; }
.fields .limit input {
  min-width: 0; width: 100%; border: none; border-bottom: 1px solid var(--border);
  border-radius: 0; background: transparent; padding: 10px 0;
  font-family: inherit; font-size: 17px; font-weight: 400; line-height: 1.4;
}
.fields .limit input:focus { box-shadow: none; border-color: var(--text); }
.unit-input { min-width: 0; }
.unit-input em { right: 0; }
.fields .primary {
  align-self: end; min-height: 49px; font-size: 16px; font-weight: 500;
  background: var(--text); border: none; justify-content: space-between;
}
.primary span { font: 20px Arial; }
.filters .row { margin-top: 20px; gap: 14px 26px; }
.check { display: flex; gap: 8px; align-items: center; cursor: pointer; }
.check input { accent-color: var(--text); }
.link, .clear { background: none; border: none; font-size: 14px; padding: 6px 0; }
.link { margin-left: auto; }
.link:hover, .clear:hover { text-decoration: underline; text-underline-offset: 4px; }
.result-head { margin: 32px 0 18px; }
.result-head select { margin-left: auto; border: none; background-color: transparent; }
h2 { margin: 0; font-size: clamp(22px, 2vw, 32px); font-weight: 500; }
h2 small { font: 400 16px system-ui; margin-left: 6px; }
.credit { font-size: 13px; color: var(--sub); border-top: 1px solid var(--line); margin-top: 28px; padding-top: 14px; }
.unavailable {
  display: flex; flex-wrap: wrap; align-items: center; gap: 18px;
  justify-content: space-between; padding: 32px 3%; background: var(--fill);
}
.unavailable p { margin: 0; font-size: 16px; word-break: keep-all; }
.unavailable button { background: none; border: none; font-weight: 500; padding: 0; }
.unavailable span { display:inline-grid; place-items:center; width: 26px; height: 26px; background: var(--text); color: white; border-radius: 3px; margin-left: 8px; }
.results.listOnly { display: block; }
.listOnly .results-list:has(> .card) { display: grid; grid-template-columns: repeat(auto-fit,minmax(min(100%, 400px),1fr)); gap: 0 32px; }
.listOnly .source, .listOnly .pager { grid-column: 1/-1; }
.results { display: grid; grid-template-columns: minmax(430px, 42%) minmax(0, 1fr); gap: 2vw; align-items: start; }
.results-list { min-width: 0; }
.source { font-size: 13px; color: var(--sub); margin: 0 0 14px; }
.pager { justify-content: center; margin-top: 20px; gap: 20px; }
.results :deep(.map-wrap) { position: sticky; top: 20px; }
.results :deep(.map) { height: clamp(420px, 71vh, 920px); }
@media(max-width: 1020px) {
  .fields { grid-template-columns: repeat(3,minmax(0,1fr)); }
  .fields .grow { grid-column: span 2; }
  .fields .primary { grid-column: 3; grid-row: 1; }
  .results { grid-template-columns: minmax(0,1fr); gap: 22px; }
  .results :deep(.map-wrap) { grid-row: 1; position: relative; top: auto; }
  .results :deep(.map) { height: clamp(240px, 38vh, 380px); }
}

@media(max-width: 600px) {
  .fields { grid-template-columns: repeat(2,minmax(0,1fr)); gap: 18px; }
  .fields .primary { grid-column: auto; grid-row: auto; }
  .filters .row { gap: 10px 14px; }
  .filters { padding: 24px 0 18px; }
  .check, .link { font-size: 13px; }
  .check input { width: 14px; height: 14px; }
  .result-head { margin-top: 24px; }
  .result-head select { font-size: 13px; }
  .unavailable { padding: 24px 18px; }
}
</style>
