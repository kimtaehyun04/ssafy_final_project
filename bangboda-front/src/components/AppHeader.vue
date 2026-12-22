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
  <header class="mast" :class="{ interior: $route.name !== 'home' }">
    <div class="inner">
      <RouterLink to="/" class="logo">
        <!-- 로고: 문 열림 도면 기호 -->
        <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="3" width="18" height="18" rx="4" /><path d="M8 17V8h8" /><path d="M8 8a9 9 0 0 1 8 9" /></svg>
        방보다
      </RouterLink>
      <nav>
        <RouterLink to="/houses">매물 찾기</RouterLink>
        <RouterLink to="/plans">내 플랜</RouterLink>
        <template v-if="auth.isLoggedIn">
          <RouterLink to="/mypage" class="me">
            마이페이지
          </RouterLink>
          <button type="button" class="logout" @click="onLogout">로그아웃</button>
        </template>
        <RouterLink v-else to="/login" class="login">로그인 <span aria-hidden="true">↗</span></RouterLink>
      </nav>
    </div>
  </header>
</template>

<style scoped>
.mast {
  position: absolute;
  inset: 0 0 auto;
  z-index: 50;
  color: #fff;
  text-shadow: 0 1px 6px #180e09aa;
}
.inner, nav, .logo { display: flex; align-items: center; }
.inner { padding: clamp(22px, 4vh, 42px) 3vw 0; justify-content: space-between; }
.logo { gap: 8px; font: 600 clamp(22px,1.7vw,34px) Batang,serif; letter-spacing: .12em; }
.logo svg { fill: none; stroke: currentColor; stroke-width: 1.8; stroke-linecap: round; width: 30px; height: 30px; }
a { text-decoration: none; }
nav { gap: 2vw; }
nav a, .logout {
  border: none;
  background: transparent;
  padding: 8px 0;
  font-size: clamp(15px,1vw,19px);
  font-weight: 500;
  text-shadow: inherit;
}
nav a:hover, .logout:hover, .router-link-exact-active:not(.logo) {
  text-decoration: underline;
  text-underline-offset: 7px;
}
@media (max-width: 640px) {
  .inner { padding: 20px 5vw 0; flex-wrap: wrap; gap: 8px; }
  nav { gap: 14px; }
  nav a, .logout { font-size: 14px; }
}
.interior {
  position: relative;
  z-index: 5;
  color: var(--text);
  text-shadow: none;
}
.interior .inner {
  width: var(--spread);
  margin: auto;
  padding: clamp(22px, 2.4vw, 38px) 0;
}
.interior .logo { font: 600 clamp(21px, 1.6vw, 30px) var(--serif); letter-spacing: .08em; }
.interior nav { gap: clamp(18px, 3vw, 50px); }
.interior nav a, .interior .logout { font-size: clamp(14px, 1vw, 17px); }
.login span { display: none; }
.interior .login span {
  display: inline-grid;
  place-items: center;
  margin-left: 8px;
  width: 24px;
  height: 24px;
  border-radius: 3px;
  background: var(--text);
  color: white;
  font: 15px Arial;
}
@media(max-width: 640px) {
  .interior .inner { padding: 16px 0; }
  .interior nav { gap: 14px; }
  .interior .logo { font-size: 19px; gap: 4px; }
  .interior .login span { display: none; }
}
</style>
