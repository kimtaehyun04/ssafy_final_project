<script setup>
// 와이어프레임: plan-detail
defineProps({ planId: String })
</script>

<template>
  <section>
    <h1>플랜 {{ planId }}</h1>
    <p class="todo">TODO: 담은 매물 순위·점수 (#11, #14, #15 담기 후보, #16·#17 담기/빼기, #24 AI 정리 요청)</p>
  </section>
</template>
