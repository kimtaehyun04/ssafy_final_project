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
    <!-- 검색 조건: 메뉴 바로 아래 한 줄. 어두운 색은 홈 사진에서 이어짐 -->
    <form class="bar" @submit.prevent="onSearch">
      <div class="line">
        <input v-model="filters.keyword" class="keyword" aria-label="지역이나 역" placeholder="지역이나 역 이름 (예: 역삼역)" />
        <label class="cond">보증금 <input v-model="filters.depositMax" type="number" min="0" placeholder="예: 3000" /> 만원까지</label>
        <label class="cond">월세 <input v-model="filters.rentMax" type="number" min="0" placeholder="예: 70" /> 만원까지</label>
        <label class="cond">면적 <input v-model="filters.areaMin" type="number" min="0" placeholder="예: 20" /> ㎡부터</label>
        <button type="submit" class="go">검색</button>
        <button type="button" class="more" :aria-expanded="showDetail" @click="showDetail = !showDetail">{{ showDetail ? '조건 접기' : '조건 더 보기' }}</button>
      </div>

      <!-- 상세 필터 (WBS 5.3) -->
      <div v-if="showDetail" class="line detail">
        <label v-for="(name, key) in HOUSING_TYPES" :key="key" class="check">
          <input v-model="filters.types" type="checkbox" :value="key" /> {{ name }}
        </label>
        <label class="check"><input v-model="filters.excludeLowFloor" type="checkbox" /> 1층·반지하 제외</label>
        <label class="check"><input v-model="filters.hasReview" type="checkbox" /> 후기 있는 매물만</label>
        <select v-model="filters.walkMinMax" aria-label="역 거리">
          <option value="">역 거리 상관없음</option>
          <option value="5">역 도보 5분 이내</option>
          <option value="10">역 도보 10분 이내</option>
          <option value="15">역 도보 15분 이내</option>
        </select>
        <select v-model="filters.recentMonths" aria-label="등록 시기">
          <option value="">등록 시기 상관없음</option>
          <option value="1">최근 1개월 등록</option>
          <option value="3">최근 3개월 등록</option>
        </select>
      </div>
    </form>

    <!-- 왼쪽 목록 + 오른쪽 화면 끝까지 지도(스크롤해도 따라옴) -->
    <div class="results">
      <!-- 지도 (핀 = 이번 쪽 매물) -->
      <HouseMap class="side-map" :houses="result.items" @search-area="onSearchArea" @select="(id) => router.push(`/houses/${id}`)" />

      <div class="list" :aria-busy="loading">
        <div class="between head">
          <h1>매물 {{ result.totalCount.toLocaleString() }}곳
            <button v-if="area" type="button" class="clear" @click="onSearch">지도 영역 해제</button></h1>
          <select v-model="filters.sort" aria-label="정렬" @change="load(1)">
            <option v-for="(name, key) in SORTS" :key="key" :value="key">{{ name }}</option>
          </select>
        </div>

        <p v-if="error" class="error state">{{ error }}</p>
        <p v-else-if="loading && result.items.length === 0" class="muted state">불러오는 중...</p>
        <p v-else-if="result.items.length === 0" class="muted state">조건에 맞는 매물이 없어요. 보증금이나 월세를 올리거나 면적을 줄여 보세요.</p>
        <template v-else>
          <!-- 쪽을 넘기는 동안 목록을 지우지 않고 흐리게만 → 화면이 출렁이지 않음 -->
          <div :class="{ stale: loading }">
            <HouseCard v-for="h in result.items" :key="h.id" :house="h" />
          </div>
          <div class="between pager">
            <button class="btn" :disabled="result.page <= 1" @click="load(result.page - 1)">이전</button>
            <span>{{ result.page }} / {{ totalPages() }}</span>
            <button class="btn" :disabled="result.page >= totalPages()" @click="load(result.page + 1)">다음</button>
          </div>
        </template>
        <p class="muted note">시연용 가상 매물이에요. 가격은 역삼동 시세를 참고했어요.</p>
      </div>
    </div>
  </section>
</template>

<style scoped>
/* ---- 검색 줄 ---- */
.bar { padding: 4px 24px 16px; background: var(--dusk); color: #fff; }
.line { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.keyword { flex: 1 1 200px; max-width: 392px; }
.bar input:not([type=checkbox]), .bar select { height: 44px; padding-block: 0; border: 0; border-radius: 6px; background-color: #fff; color: #1b1b1b; font-size: 16px; }
.bar input::placeholder { color: #444; opacity: 1; }
/* "보증금 [ ] 만원까지" 처럼 문장으로 읽히는 칸 */
.cond { display: flex; align-items: center; height: 44px; padding: 0 14px; border-radius: 6px; background: #fff; color: #1b1b1b; font-size: 16px; white-space: nowrap; cursor: text; }
.cond input { width: 90px; padding: 0 8px !important; background: none !important; text-align: right; font-weight: 700; box-shadow: none !important; appearance: textfield; }
.cond input::placeholder { font-weight: 400; }
.cond input::-webkit-inner-spin-button { display: none; }
.cond:focus-within, .bar .keyword:focus, .bar :is(button, select, .check input):focus-visible { outline: 2px solid #fff; outline-offset: 2px; }
.go { height: 44px; padding: 0 22px; border: 1px solid #fff; border-radius: 6px; background: none; color: #fff; font-size: 16px; font-weight: 700; }
.go:active { transform: scale(.97); }
.more { margin-left: auto; padding: 10px 0; border: 0; background: none; color: #fff; font-size: 16px; }
.more:hover { text-decoration: underline; text-underline-offset: 4px; }
.detail { gap: 10px 22px; margin-top: 12px; font-size: 16px; }
.check { display: flex; align-items: center; gap: 8px; min-height: 44px; cursor: pointer; }
.check input { accent-color: #fff; }

/* ---- 목록 + 지도 ---- */
.results { display: grid; grid-template-columns: 440px minmax(0, 1fr); align-items: start; }
.list { grid-column: 1; grid-row: 1; min-width: 0; padding: 0 24px 40px; }
.head { min-height: 60px; margin: 0; }
.head h1 { margin: 0; font-size: 18px; font-weight: 700; }
.head select { height: 40px; padding: 0 24px 0 4px; border: 0; background-color: transparent; background-position: right 2px center; font-size: 15px; }
.head select:focus-visible, .clear:focus-visible, .pager .btn:focus-visible { outline: 2px solid var(--text); outline-offset: 2px; }
.clear { margin-left: 10px; padding: 0; border: 0; background: none; color: var(--sub); font-size: 14px; text-decoration: underline; text-underline-offset: 3px; }
.list :deep(.house) { margin: 0 -24px; padding: 18px 24px; border: 0; border-top: 1px solid var(--line); border-radius: 0; background: none; }
@media (hover: hover) { .list :deep(.house:hover) { background: var(--fill); } }
.stale { opacity: .5; }
.state { padding: 40px 0; margin: 0; }
.pager { margin: 0 -24px; padding: 20px 24px 0; border-top: 1px solid var(--line); font-variant-numeric: tabular-nums; }
.pager .btn { border-radius: 6px; background: none; }
.note { margin: 24px 0 0; font-size: 13px; }

.side-map { grid-column: 2; grid-row: 1; position: sticky; top: 60px; }
.side-map :deep(.map) { height: calc(100vh - 60px); min-height: 420px; border-radius: 0; }

@media (max-width: 900px) {
  .bar { padding-inline: 16px; }
  .keyword { flex: 1 1 100%; max-width: none; }
  .cond { flex: 1 1 auto; }
  .cond input { flex: 1; min-width: 44px; }
  .results { grid-template-columns: minmax(0, 1fr); }
  .side-map { grid-column: 1; position: relative; top: auto; }
  .side-map :deep(.map) { height: 260px; min-height: 0; }
  .list { grid-row: 2; padding-inline: 16px; }
  .list :deep(.house), .pager { margin-inline: -16px; padding-inline: 16px; }
}
</style>
