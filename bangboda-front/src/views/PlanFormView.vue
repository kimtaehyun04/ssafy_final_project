<script setup>
// 와이어프레임: plan-new  (API #10 만들기, #11 불러오기, #12 수정, #6 조건에 맞는 매물 수)
// 주소에 planId가 있으면 "수정", 없으면 "새로 만들기" (같은 화면을 같이 씀)
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { createPlan, getPlan, updatePlan } from '../api/plans.js'
import { countHouses } from '../api/houses.js'

const props = defineProps({ planId: String })
const router = useRouter()
const isEdit = computed(() => !!props.planId)

// 가중치 5개 이름 (서버 키 → 화면 이름)
const WEIGHT_NAMES = { cost: '비용', transit: '교통', noise: '방음', light: '채광', facility: '시설' }

// 목적별 기본 가중치 (WBS 4.3, 프론트 상수). 고른 뒤 직접 고칠 수 있음
const PRESETS = [
  { name: '골고루', weights: { cost: 20, transit: 20, noise: 20, light: 20, facility: 20 } },
  { name: '돈 아끼기', weights: { cost: 40, transit: 20, noise: 15, light: 10, facility: 15 } },
  { name: '출퇴근', weights: { cost: 20, transit: 40, noise: 15, light: 10, facility: 15 } },
  { name: '조용한 집', weights: { cost: 20, transit: 15, noise: 35, light: 15, facility: 15 } },
]

// 입력 칸들 (빈 칸 = 상관없음 → 서버엔 null)
const form = reactive({
  name: '',
  withPet: false,
  moveInDate: '',
  region: '역삼동',
  depositMax: '',
  rentMax: '',
  areaMin: '',
  weights: { ...PRESETS[0].weights },
})

const saving = ref(false)
const error = ref('')
const matchCount = ref(null) // "조건에 맞는 매물 N곳"

// 가중치 합계: 100이어야 저장 가능
const weightSum = computed(() => Object.values(form.weights).reduce((a, b) => a + Number(b || 0), 0))

// 수정이면 기존 값 불러와서 칸 채우기
onMounted(async () => {
  if (!isEdit.value) return
  try {
    const p = await getPlan(props.planId)
    form.name = p.name
    form.withPet = p.withPet
    form.moveInDate = p.moveInDate ?? ''
    form.region = p.requiredConditions.region ?? ''
    form.depositMax = p.requiredConditions.depositMax ?? ''
    form.rentMax = p.requiredConditions.rentMax ?? ''
    form.areaMin = p.requiredConditions.areaMin ?? ''
    form.weights = { ...p.weights }
  } catch (e) {
    error.value = e.message
  }
})

// 빈 칸 → null, 글자 → 숫자
const toNum = (v) => (v === '' || v == null ? null : Number(v))

// 조건이 바뀔 때마다 #6으로 개수 세기 (0.4초 동안 입력이 멈추면 1번만)
let timer
watch(
  () => [form.region, form.depositMax, form.rentMax, form.areaMin],
  () => {
    clearTimeout(timer)
    timer = setTimeout(async () => {
      try {
        matchCount.value = await countHouses({
          keyword: form.region.trim(),
          depositMax: toNum(form.depositMax),
          rentMax: toNum(form.rentMax),
          areaMin: toNum(form.areaMin),
        })
      } catch {
        matchCount.value = null
      }
    }, 400)
  },
  { immediate: true },
)

async function onSubmit() {
  error.value = ''
  // 서버도 검사하지만, 먼저 화면에서 알려 주기
  if (!form.name.trim()) return (error.value = '플랜 이름을 입력해 주세요.')
  if (weightSum.value !== 100) return (error.value = `가중치 합계가 100이어야 해요. (지금 ${weightSum.value})`)

  // 명세 #10 Body 모양으로 만들기
  const body = {
    name: form.name.trim(),
    withPet: form.withPet,
    moveInDate: form.moveInDate || null,
    requiredConditions: {
      region: form.region.trim() || null,
      depositMax: toNum(form.depositMax),
      rentMax: toNum(form.rentMax),
      areaMin: toNum(form.areaMin),
    },
    weights: Object.fromEntries(Object.entries(form.weights).map(([k, v]) => [k, Number(v)])),
  }

  saving.value = true
  try {
    const { id } = isEdit.value ? await updatePlan(props.planId, body) : await createPlan(body)
    router.push(`/plans/${id}`) // 저장하면 플랜 상세로
  } catch (e) {
    error.value = e.message // 서버 메시지 그대로 (INVALID_WEIGHTS 등)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section>
    <h1>{{ isEdit ? '플랜 수정' : '새 플랜 만들기' }}</h1>

    <form class="form" @submit.prevent="onSubmit">
      <!-- 1. 기본 정보 -->
      <div class="card">
        <h2>기본 정보</h2>
        <label class="field">플랜 이름 <input v-model="form.name" maxlength="50" placeholder="예: 역삼 첫 자취" /></label>
        <div class="row">
          <label class="field">입주 예정일 <input v-model="form.moveInDate" type="date" /></label>
          <label class="check"><input v-model="form.withPet" type="checkbox" /> 반려동물과 함께 살아요</label>
        </div>
      </div>

      <!-- 2. 필수 조건 (빈 칸 = 상관없음) -->
      <div class="card">
        <h2>꼭 맞아야 하는 조건</h2>
        <p class="muted desc">비워 두면 "상관없음"이에요.</p>
        <div class="grid">
          <label class="field">지역 <input v-model="form.region" placeholder="예: 역삼동" /></label>
          <label class="field">보증금 최대 <span class="unit-input"><input v-model="form.depositMax" type="number" min="0" placeholder="예: 1000" /><em>만원</em></span></label>
          <label class="field">월세 최대 <span class="unit-input"><input v-model="form.rentMax" type="number" min="0" placeholder="예: 70" /><em>만원</em></span></label>
          <label class="field">최소 면적 <span class="unit-input"><input v-model="form.areaMin" type="number" min="0" placeholder="예: 20" /><em>㎡</em></span></label>
        </div>
        <p v-if="matchCount != null" class="count">조건에 맞는 매물 <b>{{ matchCount.toLocaleString() }}곳</b></p>
      </div>

      <!-- 3. 가중치 (무엇을 더 중요하게 볼지, 합 100) -->
      <div class="card">
        <h2>무엇을 더 중요하게 볼까요?</h2>
        <div class="row">
          <button v-for="p in PRESETS" :key="p.name" type="button" class="btn"
            :class="{ on: Object.keys(p.weights).every(k => p.weights[k] === form.weights[k]) }" @click="form.weights = { ...p.weights }">
            {{ p.name }}
          </button>
        </div>
        <div v-for="(label, key) in WEIGHT_NAMES" :key="key" class="weight">
          <span class="wname">{{ label }}</span>
          <input v-model.number="form.weights[key]" type="range" min="0" max="100" step="5" />
          <input v-model.number="form.weights[key]" type="number" min="0" max="100" class="wnum" />
        </div>
        <p class="sum" :class="{ bad: weightSum !== 100 }">
          합계 <b>{{ weightSum }}</b> / 100
          <template v-if="weightSum !== 100"> · 합계를 100으로 맞춰 주세요 ({{ weightSum > 100 ? `${weightSum - 100} 줄이기` : `${100 - weightSum} 늘리기` }})</template>
        </p>
      </div>

      <p v-if="error" class="error">{{ error }}</p>
      <!-- 아래 버튼 줄: 화면 아래에 붙어 있어서 어디서든 저장 가능 -->
      <div class="actions">
        <button type="button" class="btn" @click="router.back()">취소</button>
        <button type="submit" class="btn primary save" :disabled="saving || weightSum !== 100">{{ saving ? '저장 중...' : isEdit ? '수정 저장' : '플랜 만들기' }}</button>
      </div>
    </form>
  </section>
</template>

<style scoped>
section { max-width: 880px; margin-inline: auto; }
.form { display: flex; flex-direction: column; gap: 12px; }
.form .card + .card { margin-top: 0; }
h2 { font-size: 17px; margin: 0 0 14px; }
.desc { margin: -8px 0 14px; }
.card .field { margin-bottom: 12px; }
.field input, .field .unit-input { width: 100%; }
.grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 4px 14px; }
.check { display: flex; gap: 8px; align-items: center; font-size: 15px; margin-top: 18px; cursor: pointer; }
.count { margin: 4px 0 0; padding: 10px 14px; background: var(--accent-soft); border-radius: 8px; color: var(--accent); font-size: 14px; }
.btn.on { background: var(--accent-soft); border-color: var(--accent); color: var(--accent); }
.weight { display: flex; align-items: center; gap: 14px; margin-top: 12px; }
.wname { width: 40px; font-size: 15px; font-weight: 600; }
.weight input[type='range'] { flex: 1; }
.wnum { width: 72px; text-align: right; }
.sum { margin: 14px 0 0; font-size: 14px; color: var(--sub); }
.sum b { color: var(--text); }
.sum.bad { color: var(--red); font-weight: 600; }
.sum.bad b { color: var(--red); }
.actions { position: sticky; bottom: 0; display: flex; justify-content: flex-end; gap: 8px; padding: 14px 0; background: linear-gradient(transparent, var(--bg) 35%); }
.actions .btn { padding: 12px 22px; font-size: 15px; }
.save { min-width: 160px; }
@media (max-width: 580px) {
  .grid { grid-template-columns: minmax(0,1fr); }
  .weight { gap: 8px; }
  .actions { flex-wrap: wrap; }
}
</style>
