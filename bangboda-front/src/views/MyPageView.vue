<script setup>
// 와이어프레임: mypage  (API #2 내 정보, #3 닉네임 수정, #4 탈퇴, #26~29 후기 공개)
// 지금은 #2 만 불러와서 "토큰이 붙어서 잘 나가는지" 확인하는 용도
import { onMounted, ref } from 'vue'
import { useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const errorMessage = ref('')

onMounted(async () => {
  try {
    await auth.fetchMe()
  } catch (e) {
    errorMessage.value = e.message
  }
})
</script>

<template>
  <section>
    <h1>마이페이지</h1>
    <pre v-if="auth.member">{{ auth.member }}</pre>
    <p v-if="errorMessage" style="color: #d33">{{ errorMessage }}</p>
    <p class="todo">TODO: 닉네임 수정(#3), 활동 요약, 후기 공개 설정(#26~29), 회원 탈퇴(#4)</p>
  </section>
</template>
