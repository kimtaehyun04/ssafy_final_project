<script setup>
import AppHeader from './components/AppHeader.vue'
</script>

<template>
  <AppHeader />
  <!-- 홈 첫 화면(LandingView)은 화면 가득 써야 해서 .page 폭 제한을 뺌 -->
  <main :class="{ page: $route.name !== 'home' }">
    <RouterView />
  </main>
</template>
