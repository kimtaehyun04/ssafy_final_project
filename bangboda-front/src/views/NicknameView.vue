<script setup>
// 첫 로그인 시 닉네임 1회 입력 (MEM-01) → #3 PATCH /api/members/me
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import { updateNickname } from '../api/members.js'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const nickname = ref('')
const errorMessage = ref('')

async function onSubmit() {
  const value = nickname.value.trim()
  if (value.length < 1 || value.length > 30) {
    errorMessage.value = '닉네임은 1~30자로 입력해 주세요.'
    return
  }
  try {
    auth.member = await updateNickname(value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.replace(redirect)
  } catch (e) {
    errorMessage.value = e.message
  }
}
</script>

<template>
  <section>
    <h1>닉네임을 정해 주세요</h1>
    <form class="nickname" @submit.prevent="onSubmit">
      <input aria-label="닉네임" v-model="nickname" maxlength="30" placeholder="예: 기린" />
      <button class="btn primary" type="submit">시작하기</button>
    </form>
    <p v-if="errorMessage" class="error">{{ errorMessage }}</p>
  </section>
</template>

<style scoped>
.nickname { margin-top: 24px; display: grid; gap: 12px; }
.nickname input { min-width: 0; }
</style>
