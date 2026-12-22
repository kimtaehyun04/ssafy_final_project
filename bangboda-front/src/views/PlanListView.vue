<script setup>
// 와이어프레임: plans  (API #9 목록, #13 삭제)
import { onMounted, ref } from 'vue'
import { deletePlan, getPlans } from '../api/plans.js'

const plans = ref([])      // 서버에서 받은 플랜 목록
const loading = ref(true)
const error = ref('')

// 화면 열릴 때 목록 불러오기
async function load() {
  loading.value = true
  error.value = ''
  try {
    plans.value = await getPlans()
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

// 삭제: 명세 #13 확인 문구 그대로 물어보고 지우기
async function onDelete(plan) {
  const ok = window.confirm(
    `"${plan.name}" 플랜을 지울까요?\n담은 매물, 방문 기록, AI 분석이 함께 지워져요. 이미 공개한 후기는 남아요.`,
  )
  if (!ok) return
  try {
    await deletePlan(plan.id)
    plans.value = plans.value.filter((p) => p.id !== plan.id) // 목록에서도 빼기
  } catch (e) {
    alert(e.message)
  }
}
</script>

<template>
  <section>
    <div class="between">
      <h1>내 플랜</h1>
      <RouterLink to="/plans/new" class="btn primary">+ 새 플랜</RouterLink>
    </div>

    <p v-if="loading" class="muted">불러오는 중...</p>
    <p v-else-if="error" class="error">{{ error }}</p>

    <!-- 플랜이 하나도 없을 때 -->
    <div v-else-if="plans.length === 0" class="card empty">
      <p>아직 플랜이 없어요.</p>
      <p class="muted">이사 조건(지역·보증금·월세)을 정하고, 마음에 드는 매물을 담아 비교해 보세요.</p>
      <RouterLink to="/plans/new" class="btn primary">첫 플랜 만들기</RouterLink>
    </div>

    <!-- 플랜 카드 목록: 카드 아무 데나 누르면 상세로 -->
    <div v-else class="list">
      <article v-for="plan in plans" :key="plan.id" class="card plan" @click="$router.push(`/plans/${plan.id}`)">
        <div class="between">
          <RouterLink :to="`/plans/${plan.id}`" class="name" @click.stop>
            {{ plan.name }}
          </RouterLink>
          <span v-if="plan.withPet" class="chip blue">반려동물과 함께</span>
        </div>
        <p class="muted summary">{{ plan.summary || '조건 없음' }}</p>

        <!-- 진행 단계: 담음 → 방문 → AI 정리 -->
        <ol class="steps">
          <li :class="{ done: plan.houseCount > 0 }"><b>{{ plan.houseCount }}</b>담은 매물</li>
          <li :class="{ done: plan.visitedCount > 0 }"><b>{{ plan.visitedCount }}</b>방문</li>
          <li :class="{ done: plan.analyzedCount > 0 }"><b>{{ plan.analyzedCount }}</b>AI 정리</li>
        </ol>

        <div class="foot">
          <p v-if="plan.top" class="top">
            <span class="chip blue">1위</span> {{ plan.top.label }}. {{ plan.top.title }} · <b>{{ plan.top.totalScore }}점</b>
          </p>
          <p v-else class="top muted">아직 순위가 없어요. 매물을 담고 방문해 보세요.</p>
          <div class="row" @click.stop>
            <RouterLink :to="`/plans/${plan.id}/edit`" class="btn">조건 수정</RouterLink>
            <button type="button" class="text-btn" @click="onDelete(plan)">삭제</button>
          </div>
        </div>
      </article>
    </div>
  </section>
</template>

<style scoped>
.list { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 420px), 1fr)); gap: 12px; }
.list .card + .card { margin-top: 0; }
.plan { cursor: pointer; transition: border-color 0.12s, box-shadow 0.12s; }
.plan:hover { border-color: var(--accent-muted); box-shadow: 0 4px 14px rgba(95, 63, 38, 0.08); }
.name { font: 600 22px/1.35 var(--serif); overflow-wrap: anywhere; text-decoration: none; }
.summary { margin: 6px 0 14px; }
.steps { background: var(--bg); display: flex; list-style: none; margin: 0; padding: 0; border: 1px solid var(--line); border-radius: 10px; overflow: hidden; }
.steps li { flex: 1; padding: 10px 0; text-align: center; font-size: 13px; color: var(--sub); position: relative; }
.steps li + li { border-left: 1px solid var(--line); }
.steps b { display: block; font-size: 20px; color: var(--faint); }
.steps li.done b { color: var(--accent); }
.foot { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px; margin-top: 14px; }
.top { margin: 0; font-size: 14px; }
.empty { text-align: center; padding: 40px; }
</style>
