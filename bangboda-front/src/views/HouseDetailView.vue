<script setup>
// 와이어프레임: listing-detail
defineProps({ houseId: String })
</script>

<template>
  <section>
    <h1>매물 상세 {{ houseId }}</h1>
    <p class="todo">TODO: 실거래 정보·지도·후기 (#7 GET /houses/{houseId}, #8 후기, #16 담기)</p>
  </section>
</template>
