<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from './components/AppHeader.vue'

const route = useRoute()
const headings = {
  houses: 'Find Your Room',
  'house-detail': 'Room Details',
  plans: 'My Plans',
  'plan-new': 'New Plan',
  'plan-edit': 'Edit Plan',
  'plan-detail': 'My Plan',
  'visit-record': 'Visit Notes',
  'ai-review': 'AI Review',
  mypage: 'My Page',
}
const heading = computed(() => headings[route.name])
const entry = computed(() => ['login', 'nickname', 'not-found'].includes(route.name))
</script>

<template>
  <AppHeader />
  <div v-if="heading" class="panorama" :class="$route.name" aria-hidden="true">
    <span>{{ heading }}</span>
  </div>
  <main :class="{ page: heading, entry, explore: $route.name === 'houses' }">
    <RouterView />
  </main>
</template>

<style scoped>
.panorama, .entry {
  --shade: linear-gradient(#21170f88, #25160c44 65%, #21130766);
  --town: url('./assets/landing/seoul.png');
  --window: url('./assets/landing/window.jpg');
}
.panorama {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 200px;
  padding: 106px 16px 48px;
  color: white;
  background: var(--shade), var(--town) 55% 11% / max(100%, 980px) auto;
  font: 400 clamp(min(10vw, 40px), 4vw, 68px)/1.1 var(--serif);
  letter-spacing: -.035em;
  text-shadow: 0 2px 16px #180f0880;
}
.panorama::before {
  content: '';
  position: absolute;
  inset: 0 3vw;
  background: linear-gradient(90deg, #fff2 1px, transparent 1px) 0 0/16.6667% 100%;
  border-right: 1px solid #fff2;
}
.panorama.houses { min-height: clamp(255px, 32vh, 375px); padding-bottom: 70px; }
.panorama:is(.plans,.plan-new,.plan-edit,.plan-detail,.ai-review) {
  background: var(--shade), var(--window) center 46% / cover;
}
.panorama:is(.mypage,.visit-record,.house-detail) {
  background: var(--shade), var(--town) 75% 82% / max(100%, 960px) auto;
}
.explore { position: relative; max-width: 1620px; padding-top: 0; margin-top: -44px; }
.entry {
  min-height: 100svh;
  padding: 120px 5vw 64px;
  display: grid;
  place-items: center;
  background: var(--shade), var(--town) 86% bottom / max(100%, 205svh) auto;
}
.entry > :deep(section) {
  width: min(100%, 480px);
  min-width: 0;
  background: var(--paper);
  border-radius: 10px;
  padding: clamp(24px, 4vw, 54px) clamp(16px, 3vw, 40px);
  text-align: center;
  box-shadow: 0 16px 64px #24140738;
  word-break: keep-all;
}
.entry :deep(h1) { margin: 0; font-size: clamp(23px, 2.6vw, 32px); }
.entry :deep(a) { display: inline-block; margin-top: 22px; color: var(--accent); text-underline-offset: 5px; }
@media(max-width: 640px) {
  .panorama { padding-top: 110px; padding-bottom: 34px; }
  .panorama.houses { min-height: 236px; }
}
</style>
