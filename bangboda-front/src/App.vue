<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from './components/AppHeader.vue'

const route = useRoute()
const headings = {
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
  <div v-if="heading" class="chapter" :class="$route.name" aria-hidden="true">
    <span>{{ heading }}</span>
  </div>
  <main :class="{ page: !!heading || $route.name === 'houses', entry, explore: $route.name === 'houses' }">
    <RouterView />
  </main>
</template>

<style scoped>
.chapter {
  max-width: 1140px;
  margin: 0 auto;
  padding: 0 clamp(16px, 3vw, 42px);
  display: grid;
  grid-template-columns: 5fr 7fr;
  align-items: center;
  font: 400 clamp(40px, 5vw, 78px)/1 var(--serif);
  letter-spacing: -.05em;
}
.chapter::after {
  content: '';
  height: clamp(125px, 13vw, 190px);
  background: url('./assets/landing/window.jpg') center 55% / cover;
}
.chapter:is(.house-detail,.visit-record)::after {
  background: url('./assets/landing/seoul.png') center top / 100% auto;
}
.chapter:is(.mypage,.ai-review)::after {
  background: url('./assets/landing/seoul.png') center bottom / 100% auto;
}
.explore { width: var(--spread); max-width: none; padding: 0 0 80px; }
.entry {
  width: var(--spread);
  min-height: 76svh;
  margin: 0 auto;
  display: grid;
  grid-template-columns: 55% 45%;
  background: var(--fill);
}
.entry::before {
  content: '';
  background: url('./assets/landing/seoul.png') 87% bottom / max(100%, 158svh) auto no-repeat;
}
.entry > :deep(section) {
  width: min(100%, 450px);
  min-width: 0;
  place-self: center;
  padding: 44px 16px;
  text-align: center;
  word-break: keep-all;
}
.entry :deep(h1) { margin: 0; font-size: clamp(23px, 2.6vw, 32px); }
.entry :deep(a) { display: inline-block; margin-top: 22px; text-underline-offset: 5px; }
@media(max-width: 760px) {
  .chapter { grid-template-columns: 1fr 42%; font-size: clamp(27px, 7vw, 40px); }
  .chapter::after { height: 94px; }
  .chapter:is(.house-detail,.visit-record,.mypage,.ai-review)::after { background-size: max(100%, 205px) auto; }
  .entry { width: 100%; grid-template-columns: 100%; grid-template-rows: 32svh auto; }
  .entry::before { background-size: max(100%, 68svh) auto; }
}
</style>
