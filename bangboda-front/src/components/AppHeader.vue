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
  <header class="header" :class="{ onhome: $route.name === 'home', wide: $route.name === 'houses' }">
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
            <span class="avatar" aria-hidden="true">{{ (auth.member?.nickname ?? '나').slice(0, 1) }}</span>
            마이페이지
          </RouterLink>
          <button type="button" class="logout" @click="onLogout">로그아웃</button>
        </template>
        <RouterLink v-else to="/login" class="login">로그인</RouterLink>
      </nav>
    </div>
  </header>
</template>

<style scoped>
.header { position: sticky; top: 0; z-index: 50; background: rgba(255, 255, 255, 0.92); backdrop-filter: blur(8px); border-bottom: 1px solid var(--line); }
/* 본문(.page)과 같은 폭으로 맞춤 */
.inner { max-width: 960px; height: 60px; margin: 0 auto; padding: 0 16px; display: flex; justify-content: space-between; align-items: center; }
.logo { display: flex; align-items: center; gap: 8px; font-weight: 800; font-size: 20px; letter-spacing: -0.03em; text-decoration: none; color: var(--text); }
.logo svg { width: 26px; height: 26px; fill: var(--blue); stroke: #fff; stroke-width: 1.8; stroke-linecap: round; stroke-linejoin: round; }
nav { display: flex; gap: 4px; align-items: center; }
nav a, .logout { padding: 8px 12px; border-radius: 8px; font-size: 15px; font-weight: 500; color: #4e5968; text-decoration: none; border: none; background: none; }
nav a:hover, .logout:hover { background: var(--fill); color: var(--text); }
nav a.router-link-exact-active { color: var(--blue); font-weight: 700; }
.me { display: flex; align-items: center; gap: 6px; }
.avatar { display: inline-grid; place-items: center; width: 24px; height: 24px; border-radius: 50%; background: var(--blue-soft); color: var(--blue); font-size: 12px; font-weight: 700; }
.logout { color: var(--faint); font-size: 14px; }
.login { background: var(--blue) !important; color: #fff !important; font-weight: 700 !important; margin-left: 4px; }
/* 매물 찾기는 본문이 넓어서 메뉴 폭도 맞춤 */
.wide .inner { max-width: 1320px; }
/* 홈을 드나들 때 로고·메뉴가 끊기지 않고 제자리로 움직이게 이름표를 붙임 (App.vue 전환) */
.logo { view-transition-name: logo; }
nav { view-transition-name: nav; }
/* 홈 첫 화면: 영상 위에 투명하게 겹침 */
.header.onhome { position: absolute; inset: 0 0 auto; background: transparent; backdrop-filter: none; border-bottom: none; }
.onhome .inner { max-width: none; height: auto; padding: clamp(22px, 4vh, 42px) 3vw 0; }
.onhome .logo, .onhome nav a, .onhome .logout { color: #fff; text-shadow: 0 1px 6px #180e09aa; }
.onhome .logo svg { fill: none; stroke: #fff; }
.onhome nav a:hover, .onhome .logout:hover { background: rgba(255, 255, 255, 0.15); color: #fff; }
.onhome nav a.router-link-exact-active { color: #fff; }
.onhome .avatar { background: rgba(255, 255, 255, 0.2); color: #fff; }
</style>
