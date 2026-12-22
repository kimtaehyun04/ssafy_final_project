<script setup>
// Google 로그인 버튼 (Google Identity Services)
// 버튼을 누르고 로그인하면 Google 이 "ID 토큰(credential)"을 줍니다 → 부모에게 전달(emit)
import { onMounted, ref } from 'vue'

const emit = defineEmits(['credential'])
const buttonEl = ref(null)
const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID
const errorMessage = ref('')

// index.html 의 Google 스크립트는 async 로 받기 때문에 준비될 때까지 잠깐 기다림
function waitForGoogle(timeoutMs = 5000) {
  return new Promise((resolve, reject) => {
    const start = Date.now()
    const timer = setInterval(() => {
      if (window.google?.accounts?.id) {
        clearInterval(timer)
        resolve(window.google)
      } else if (Date.now() - start > timeoutMs) {
        clearInterval(timer)
        reject(new Error('Google 로그인 스크립트를 불러오지 못했어요.'))
      }
    }, 100)
  })
}

onMounted(async () => {
  if (!clientId) {
    errorMessage.value = '.env 에 VITE_GOOGLE_CLIENT_ID 가 비어 있어요. README 의 "Google 클라이언트 ID 발급"을 보고 넣어 주세요.'
    return
  }
  try {
    const google = await waitForGoogle()
    google.accounts.id.initialize({
      client_id: clientId,
      callback: (response) => emit('credential', response.credential), // credential = ID 토큰
    })
    google.accounts.id.renderButton(buttonEl.value, {
      theme: 'outline',
      size: 'large',
      text: 'signin_with',
      shape: 'pill',
      locale: 'ko',
      width: 280,
    })
  } catch (e) {
    errorMessage.value = e.message
  }
})
</script>

<template>
  <div>
    <div ref="buttonEl"></div>
    <p v-if="errorMessage" class="error">{{ errorMessage }}</p>
  </div>
</template>

<style scoped>
.error { color: var(--red); font-size: 14px; }
</style>
