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

    <!-- 플랜 카드 목록 -->
    <div v-else>
      <div v-for="plan in plans" :key="plan.id" class="card">
        <div class="between">
          <RouterLink :to="`/plans/${plan.id}`" class="name">
            {{ plan.name }} <span v-if="plan.withPet" class="chip">🐾 반려동물</span>
          </RouterLink>
          <div class="row">
            <RouterLink :to="`/plans/${plan.id}/edit`" class="btn">수정</RouterLink>
            <button class="btn danger" @click="onDelete(plan)">삭제</button>
          </div>
        </div>
        <p class="muted">{{ plan.summary || '조건 없음' }}</p>

        <!-- 진행 숫자: 담음 → 방문 → AI 정리 -->
        <div class="row steps">
          <span>담은 매물 <b>{{ plan.houseCount }}</b></span>
          <span>방문 <b>{{ plan.visitedCount }}</b></span>
          <span>AI 정리 <b>{{ plan.analyzedCount }}</b></span>
        </div>

        <!-- 1위 매물 (추천 #14가 생기면 서버가 채워 줌) -->
        <p v-if="plan.top" class="top">
          🏆 1위 {{ plan.top.label }}. {{ plan.top.title }} ({{ plan.top.totalScore }}점)
        </p>
      </div>
    </div>
  </section>
</template>

<style scoped>
.name { font-size: 18px; font-weight: 700; text-decoration: none; }
.steps { gap: 16px; font-size: 14px; }
.top { margin: 8px 0 0; font-size: 14px; }
.empty { text-align: center; padding: 32px; }
</style>
