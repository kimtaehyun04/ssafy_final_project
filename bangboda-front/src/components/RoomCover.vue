<script setup>
import { ref } from 'vue'

const slides = [
  { id: 'light', alt: '햇살이 드는 창가와 나무 의자' },
  { id: 'town', alt: '해 질 녘 서울 골목' },
  { id: 'room', alt: '창가와 책상이 있는 작은 방' },
]
const current = ref(0)
function step(direction) {
  current.value = (current.value + direction + slides.length) % slides.length
}
</script>

<template>
  <div class="cover" role="group" aria-label="방보다 사진">
    <div class="caption">
      <h1><span lang="en">Rooms</span>매물 찾기</h1>
      <div class="controls">
        <button type="button" aria-label="이전 사진" @click="step(-1)">←</button>
        <button type="button" aria-label="다음 사진" @click="step(1)">→</button>
        <small aria-live="polite">0{{ current + 1 }} <i></i> 0{{ slides.length }}</small>
      </div>
    </div>
    <div class="photo">
      <div v-for="(slide, i) in slides" :key="slide.id" role="img" :aria-label="slide.alt"
        :aria-hidden="i !== current" :class="[slide.id, { active: i === current }]"></div>
    </div>
  </div>
</template>

<style scoped>
.cover { display: grid; grid-template-columns: 1fr 2fr; border-block: 1px solid var(--line); }
.caption {
  display: flex; flex-direction: column; justify-content: space-between;
  padding: clamp(26px, 3vw, 54px) 0;
  gap: 40px;
}
h1 { font: 400 clamp(16px, 1.2vw, 21px) var(--serif); margin: 0; letter-spacing: .06em; }
h1 span {
  display: block;
  margin: 0 0 18px -.04em;
  font: 400 min(8vw, 148px)/.92 var(--serif);
  letter-spacing: -.035em;
}
.controls, small { display: flex; gap: 8px; align-items: center; }
button {
  display: grid; place-items: center;
  width: 44px; height: 44px; border: 1px solid var(--border);
  border-radius: 50%; background: none; font: 20px Arial;
}
button:hover { color: white; background: var(--text); border-color: var(--text); }
small { margin-left: 14px; font: 14px var(--serif); }
i { width: 36px; height: 1px; background: var(--border); }
.photo { container-type: size; position: relative; overflow: hidden; background: var(--fill); }
.photo div {
  position: absolute; inset: 0; opacity: 0;
  background: url('../assets/landing/seoul.png') center top / max(100%, 204cqh) auto no-repeat;
}
.photo .light { background: url('../assets/landing/window.jpg') center 55% / cover; }
.photo .room { background-position: 84% bottom; }
.photo .active { opacity: 1; }
@media(prefers-reduced-motion:no-preference) {
  .photo div { transition: opacity .8s, transform 1.3s; transform: scale(1.035); }
  .photo .active { transform: none; }
  button { transition: background .25s, color .25s; }
}
@media(max-width: 700px) {
  .cover { grid-template-columns: 1fr; }
  .caption { flex-direction: row; align-items: center; padding: 24px 0; gap: 8px; }
  h1 span { font-size: 54px; margin-bottom: 10px; }
  .photo { height: clamp(148px, 45vw, 240px); }
  small { display: none; }
}
</style>
