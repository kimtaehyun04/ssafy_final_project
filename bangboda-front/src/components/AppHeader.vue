<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const router = useRouter()

async function onLogout() {
  await auth.logout() // #1-2
  router.push({ name: 'home' })
}
</script>

<template>
  <header class="header">
    <RouterLink to="/" class="logo">방보다</RouterLink>
    <nav>
      <RouterLink to="/">매물 찾기</RouterLink>
      <RouterLink to="/plans">내 플랜</RouterLink>
      <template v-if="auth.isLoggedIn">
        <RouterLink to="/mypage">{{ auth.member?.nickname ?? '마이페이지' }}</RouterLink>
        <button @click="onLogout">로그아웃</button>
      </template>
      <RouterLink v-else to="/login">로그인</RouterLink>
    </nav>
  </header>
</template>

<style scoped>
.header { display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; border-bottom: 1px solid #eee; }
.logo { font-weight: 700; font-size: 20px; text-decoration: none; }
nav { display: flex; gap: 16px; align-items: center; }
nav a { text-decoration: none; }
nav a.router-link-exact-active { font-weight: 700; }
</style>
