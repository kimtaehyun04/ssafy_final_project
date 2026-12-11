<script setup>
// 와이어프레임: plan-new  (planId 가 있으면 수정 모드)
// 새로 만들기: #10 POST /plans, 수정: #11 GET + #12 PUT, 조건 맞는 매물 수: #6
const props = defineProps({ planId: String })
</script>

<template>
  <section>
    <h1>{{ props.planId ? `플랜 ${props.planId} 수정` : '새 플랜 만들기' }}</h1>
    <p class="todo">TODO: 조건·가중치 입력, "조건에 맞는 매물 N곳" (#6)</p>
  </section>
</template>
