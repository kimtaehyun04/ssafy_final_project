<script setup>
// 와이어프레임: ai-review
defineProps({ analysisId: String })
</script>

<template>
  <section>
    <h1>AI 정리 결과 {{ analysisId }}</h1>
    <p class="todo">TODO: AI 점수·근거 (#25 폴링), 확정 점수 저장 (#20)</p>
  </section>
</template>
