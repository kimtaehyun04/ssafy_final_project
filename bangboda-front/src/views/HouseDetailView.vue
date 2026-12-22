<script setup>
// 와이어프레임: listing-detail = 매물 상세 (API #7, 담기 #16, 빼기 #17)
// 로그인 안 해도 볼 수 있음. 로그인했으면 "어느 플랜 기준으로 볼지" 고르고 담기/빼기
import { computed, defineAsyncComponent, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import HouseReviews from '../components/HouseReviews.vue'
import { getHouse } from '../api/houses.js'
import { getPlans, removeHouse, saveHouse } from '../api/plans.js'
import { useAuthStore } from '../stores/auth.js'
import RoomPlan from '../components/RoomPlan.vue'
// 3D(three.js)는 커서 상세 화면을 열 때만 따로 불러옴 → 첫 화면이 느려지지 않게
const Room3D = defineAsyncComponent(() => import('../components/Room3D.vue'))
import { layoutKind, LAYOUT_NAMES } from '../utils/roomLayout.js'
import { HOUSING_TYPES, areaText, floorText, priceText, stationText } from '../utils/format.js'

const props = defineProps({ houseId: { type: String, required: true } })
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const house = ref(null)
const plans = ref([])                                    // 내 플랜들 (로그인했을 때만)
const planId = ref(route.query.planId ?? '')             // 지금 기준 플랜 (?planId=3 으로 들어오면 그걸로)
const loading = ref(true)
const busy = ref(false)                                  // 담기/빼기 중
const error = ref('')

const CONDITION_NAMES = { REGION: '지역', DEPOSIT: '보증금', RENT: '월세', AREA: '면적' }
const RESULT_TEXT = { MATCHED: '맞음', NOT_MATCHED: '안 맞음', UNCHECKED: '확인 필요' }
const RESULT_CLASS = { MATCHED: 'ok', NOT_MATCHED: 'bad', UNCHECKED: 'warn' }

// 매물 불러오기 (planId가 있으면 planMatch도 같이 옴)
async function loadHouse() {
  error.value = ''
  try {
    house.value = await getHouse(props.houseId, planId.value || null)
  } catch (e) {
    error.value = e.message
  }
}

// 처음 + 매물 번호가 바뀔 때
watch(
  () => props.houseId,
  async () => {
    loading.value = true
    if (auth.isLoggedIn && plans.value.length === 0) {
      try {
        plans.value = await getPlans()
        if (!planId.value && plans.value.length > 0) planId.value = String(plans.value[0].id) // 첫 플랜 기본
      } catch {
        /* 플랜 못 불러와도 매물은 보여 줌 */
      }
    }
    await loadHouse()
    loading.value = false
  },
  { immediate: true },
)

// 플랜을 바꾸면 그 플랜 기준으로 다시 비교
watch(planId, loadHouse)

const match = computed(() => house.value?.planMatch)

// 방 미리보기: 3D / 평면도 중 무엇을 볼지
const roomView = ref('3d')
const layoutName = computed(() => LAYOUT_NAMES[layoutKind(Number(house.value?.area) || 20)])

// 담기 / 빼기
async function toggleSave() {
  busy.value = true
  try {
    if (match.value.saved) {
      await removeHouse(planId.value, house.value.id) // #17
    } else {
      await saveHouse(planId.value, house.value.id)   // #16
    }
    await loadHouse() // 담김 표시 새로고침
  } catch (e) {
    alert(e.message)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section>
    <p v-if="loading" class="muted">불러오는 중...</p>
    <p v-else-if="error" class="error">{{ error }}</p>

    <template v-else-if="house">
      <button class="back" @click="router.back()">← 목록으로</button>
      <h1>{{ house.title }}</h1>
      <p class="muted">{{ house.region }} {{ house.jibun ?? '(지번 비공개)' }} · {{ HOUSING_TYPES[house.housingType] }}</p>

      <!-- 위: 왼쪽 핵심 정보 / 오른쪽 플랜 비교·담기 (가격 보자마자 담을 수 있게) -->
      <div class="top-grid">
        <div class="card">
          <p class="price">{{ priceText(house.deposit, house.monthlyRent) }}</p>
          <div class="tiles">
            <div><span>전용면적</span><b>{{ areaText(house.area) }}</b></div>
            <div><span>층</span><b>{{ floorText(house.floor) }}</b></div>
            <div><span>가까운 역</span><b>{{ stationText(house.station) }}</b></div>
          </div>
          <dl class="info">
            <dt>건축년도</dt><dd>{{ house.buildYear ?? '-' }}</dd>
            <dt>계약일</dt><dd>{{ house.contractDate }}</dd>
            <dt>계약 기간</dt><dd>{{ house.contractTerm ?? '-' }}</dd>
          </dl>
          <!-- 데이터 출처 (WBS 8.3) -->
          <p class="muted source">
            출처: {{ house.source.label }} ({{ house.source.contractMonth }} 계약)
            <template v-if="house.source.usedInScore"> · 비용 점수 계산에 사용</template>
          </p>
        </div>

      <!-- 플랜 기준 비교 + 담기 (로그인했을 때만) -->
      <div v-if="auth.isLoggedIn" class="card side">
        <div class="between">
          <h2>내 플랜과 비교</h2>
          <select v-if="plans.length" v-model="planId">
            <option v-for="p in plans" :key="p.id" :value="String(p.id)">{{ p.name }}</option>
          </select>
        </div>

        <p v-if="plans.length === 0" class="muted">
          플랜이 없어요. <RouterLink to="/plans/new">플랜을 먼저 만들어 주세요.</RouterLink>
        </p>

        <template v-else-if="match">
          <p>조건 {{ match.total }}개 중 <b>{{ match.matched }}개 맞음</b>
            <span v-if="match.unchecked" class="muted"> · {{ match.unchecked }}개 확인 필요</span></p>
          <div class="row">
            <span v-for="i in match.items" :key="i.condition" class="chip" :class="RESULT_CLASS[i.result]">
              {{ CONDITION_NAMES[i.condition] }} {{ RESULT_TEXT[i.result] }}<template v-if="i.reason"> ({{ i.reason }})</template>
            </span>
          </div>
          <div class="row actions">
            <button class="btn" :class="match.saved ? 'danger' : 'primary'" :disabled="busy" @click="toggleSave">
              {{ match.saved ? '플랜에서 빼기' : '+ 이 플랜에 담기' }}
            </button>
            <RouterLink v-if="match.saved" :to="`/plans/${match.planId}`" class="btn">플랜 보러 가기</RouterLink>
          </div>
        </template>
      </div>
      <div v-else class="card side">
        <p class="muted">로그인하면 내 플랜 조건과 비교하고 매물을 담을 수 있어요.</p>
        <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="btn primary">로그인</RouterLink>
      </div>

      </div>

      <!-- 방 미리보기: 면적·유형으로 만든 예시 배치 (실제 도면 아님) -->
      <div v-if="house.area != null" class="card">
        <div class="between">
          <h2>방 미리보기 <span class="chip">{{ layoutName }} 예시</span></h2>
          <div class="row">
            <button class="btn" :class="{ primary: roomView === '3d' }" @click="roomView = '3d'">3D</button>
            <button class="btn" :class="{ primary: roomView === 'plan' }" @click="roomView = 'plan'">평면도</button>
          </div>
        </div>
        <Room3D v-if="roomView === '3d'" :house="house" />
        <div v-else class="plan-wrap"><RoomPlan :house="house" :scale="40" detailed /></div>
        <p class="notice">
          ⓘ 실제 도면이 아니에요. 전용면적 {{ house.area }}㎡와 {{ HOUSING_TYPES[house.housingType] }} 유형으로 만든 예시 배치예요.
        </p>
      </div>

      <!-- 현장에서 확인할 것 -->
      <div class="card">
        <h2>방문할 때 꼭 확인하세요</h2>
        <p class="muted">실거래 데이터에는 없는 정보예요.</p>
        <div class="row">
          <span v-for="c in house.checkOnSite" :key="c" class="chip warn">{{ c }}</span>
        </div>
      </div>

      <HouseReviews :house-id="houseId" />

    </template>
  </section>
</template>

<style scoped>
h2 { font-size: 17px; margin: 0 0 10px; }
.back { background: none; border: none; color: var(--sub); padding: 0; margin-bottom: 8px; font-size: 14px; }
.back:hover { color: var(--text); }
.top-grid { display: grid; grid-template-columns: minmax(0,1fr) 340px; gap: 12px; align-items: start; margin-bottom: 12px; }
.top-grid .card + .card { margin-top: 0; }
.side { position: sticky; top: 76px; }
.price { color: var(--accent); font-size: 26px; font-weight: 800; margin: 0 0 16px; letter-spacing: -0.02em; }
.tiles { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 14px; }
.tiles div { background: var(--fill); border-radius: 10px; padding: 12px 14px; }
.tiles span { display: block; font-size: 13px; color: var(--sub); margin-bottom: 2px; }
.tiles b { font-size: 15px; }
.info { display: grid; grid-template-columns: 80px 1fr; gap: 6px 12px; margin: 0; font-size: 14px; }
.info dt { color: var(--sub); }
.info dd { margin: 0; }
.actions { margin-top: 14px; }
.actions .btn { flex: 1; }
.source { margin: 14px 0 0; padding-top: 12px; border-top: 1px solid var(--line); font-size: 13px; }
.notice { margin: 10px 0 0; font-size: 13px; color: var(--sub); }
.plan-wrap { background: var(--bg); border-radius: 6px; display: flex; justify-content: center; padding: 8px 0; overflow-x: auto; }
h2 .chip { font-weight: 500; margin-left: 6px; vertical-align: 2px; }
@media (max-width: 820px) { .top-grid { grid-template-columns: 1fr; } .side { position: static; } }
</style>
