<script setup>
// 와이어프레임: visit-record
defineProps({ visitId: String })
</script>

<template>
  <section>
    <h1>방문 기록 {{ visitId }}</h1>
    <p class="todo">TODO: 체크리스트·메모 (#19 조회, #20 저장, #21 삭제, #22·#23 사진, #24 AI 정리 요청)</p>
  </section>
</template>
