<script setup>
// 매물 찾기 맨 위 제목 (사진 없이 글자만)
</script>

<template>
  <div class="cover">
    <h1><span lang="en">Rooms</span>매물 찾기</h1>
  </div>
</template>

<style scoped>
.cover { border-block: 1px solid var(--line); padding: clamp(26px, 3vw, 48px) 0; }
h1 { font: 400 clamp(16px, 1.2vw, 21px) var(--serif); margin: 0; letter-spacing: .06em; }
h1 span {
  display: block;
  margin: 0 0 14px -.04em;
  font: 400 min(8vw, 120px)/.92 var(--serif);
  letter-spacing: -.035em;
}
@media(max-width: 700px) {
  .cover { padding: 24px 0; }
  h1 span { font-size: 54px; margin-bottom: 10px; }
}
</style>
