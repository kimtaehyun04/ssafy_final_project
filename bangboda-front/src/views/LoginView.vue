<script setup>
// 와이어프레임: login
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import GoogleLoginButton from '../components/GoogleLoginButton.vue'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const loading = ref(false)
const errorMessage = ref('')

// Google 에서 ID 토큰을 받으면 → 우리 서버 #1 로그인 API 호출
async function onCredential(idToken) {
  loading.value = true
  errorMessage.value = ''
  try {
    await auth.loginWithGoogle(idToken)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    if (!auth.member?.nickname) {
      // 처음 로그인(닉네임 없음) → 닉네임 입력 화면 (MEM-01)
      router.replace({ name: 'nickname', query: { redirect } })
    } else {
      router.replace(redirect)
    }
  } catch (e) {
    errorMessage.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="login">
    <h1>방보다 로그인</h1>
    <p>Google 계정으로 시작하세요.<br>처음 로그인하면 자동으로 가입돼요.</p>
    <GoogleLoginButton @credential="onCredential" />
    <p v-if="loading">로그인 중...</p>
    <p v-if="errorMessage" class="error">{{ errorMessage }}</p>
    <RouterLink to="/houses" class="todo">로그인 없이 매물 둘러보기</RouterLink>
  </section>
</template>

<style scoped>
.login { display: flex; flex-direction: column; align-items: center; gap: 12px; }
p { color: var(--sub); line-height: 1.8; }
.error { color: var(--red); }
</style>
