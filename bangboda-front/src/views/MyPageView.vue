<script setup>
// 와이어프레임: mypage  (API #2 내 정보, #3 닉네임 수정, #4 탈퇴)
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { updateNickname, withdraw } from '../api/members.js'
import ReviewSettings from '../components/ReviewSettings.vue'
import { useAuthStore } from '../stores/auth.js'

const auth = useAuthStore()
const router = useRouter()

const editing = ref(false)   // 닉네임 고치는 중인지
const nickname = ref('')
const error = ref('')
const saving = ref(false)

// 들어올 때마다 최신 정보(활동 숫자 포함) 다시 받기
onMounted(async () => {
  try {
    await auth.fetchMe()
  } catch (e) {
    error.value = e.message
  }
})

async function refreshActivities() {
  try {
    await auth.fetchMe()
  } catch (err) {
    error.value = err.message
  }
}

function startEdit() {
  nickname.value = auth.member.nickname
  editing.value = true
}

// #3 닉네임 저장 → 응답이 #2와 같은 모양이라 그대로 바꿔 끼움
async function saveNickname() {
  const name = nickname.value.trim()
  if (name.length < 1 || name.length > 30) return (error.value = '닉네임은 1~30자로 입력해 주세요.')
  saving.value = true
  error.value = ''
  try {
    auth.member = await updateNickname(name)
    editing.value = false
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

async function onLogout() {
  await auth.logout()
  router.push({ name: 'home' })
}

// #4 탈퇴: 되돌릴 수 없어서 한 번 더 물어봄
async function onWithdraw() {
  const ok = window.confirm('정말 탈퇴할까요?\n플랜, 담은 매물, 방문 기록, AI 분석, 공개한 후기가 모두 지워지고 되돌릴 수 없어요.')
  if (!ok) return
  try {
    await withdraw()
    auth.clear() // 서버가 쿠키도 지워 줌, 화면의 로그인 상태도 비우기
    alert('탈퇴했어요. 그동안 고마웠어요.')
    router.push({ name: 'home' })
  } catch (e) {
    alert(e.message)
  }
}
</script>

<template>
  <section>
    <h1>마이페이지</h1>
    <p v-if="error" class="error">{{ error }}</p>

    <template v-if="auth.member">
      <!-- 내 정보 + 활동 숫자 한 카드 -->
      <div class="card profile">
        <span class="avatar" aria-hidden="true">{{ (editing ? nickname : auth.member.nickname)?.slice(0, 1) || '?' }}</span>
        <div class="who">
          <div v-if="!editing" class="name-row">
            <p class="nick">{{ auth.member.nickname }}</p>
            <button type="button" class="edit" @click="startEdit">닉네임 수정</button>
          </div>
          <form v-else class="name-row" @submit.prevent="saveNickname" @keydown.esc="editing = false">
            <input v-model="nickname" maxlength="30" class="nick-input" aria-label="새 닉네임" autofocus />
            <span class="len">{{ nickname.length }}/30</span>
            <button type="submit" class="btn sm primary" :disabled="saving">저장</button>
            <button type="button" class="btn sm" @click="editing = false">취소</button>
          </form>
          <p class="muted">{{ auth.member.email }} · {{ auth.member.joinedAt }} 가입</p>
        </div>
        <div class="stats">
          <RouterLink to="/plans"><b>{{ auth.member.planCount }}</b><span>플랜</span></RouterLink>
          <div><b>{{ auth.member.visitCount }}</b><span>방문 기록</span></div>
          <div><b>{{ auth.member.publicReviewCount }}</b><span>공개 후기</span></div>
        </div>
      </div>

      <!-- 후기 공개 설정 (#26~29) : 태현 WBS 9.1 -->
      <div class="card">
        <h2>내 방문 기록·후기 공개 설정</h2>
        <ReviewSettings @changed="refreshActivities" />
      </div>

      <!-- 로그아웃은 위 메뉴에 있음. 탈퇴는 되돌릴 수 없어서 눈에 덜 띄게 맨 아래 작은 글씨로 -->
      <div class="bottom">
        <button type="button" class="text-btn" @click="onWithdraw">회원 탈퇴</button>
      </div>
    </template>
  </section>
</template>

<style scoped>
h2 { font-size: 16px; margin: 0 0 12px; }
.card p { margin: 0; }
.card + .card { margin-top: 12px; }

.profile { display: flex; align-items: center; gap: 16px; padding: 20px 24px; }
.avatar { font-family: var(--serif); flex: none; width: 52px; height: 52px; border-radius: 50%; background: var(--accent-soft); color: var(--accent); display: grid; place-items: center; font-size: 22px; font-weight: 700; }
.who { flex: 1; min-width: 0; }
.name-row { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; min-height: 36px; }
.nick { font: 600 21px var(--serif); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.edit { border: none; background: none; padding: 2px 4px; font-size: 13px; color: var(--sub); text-decoration: underline; text-underline-offset: 3px; }
.edit:hover { color: var(--accent); }
.nick-input { width: 220px; height: 34px; font-size: 16px; font-weight: 600; padding: 0 10px; }
.len { font-size: 12px; color: var(--faint); width: 36px; }
.btn.sm { padding: 6px 12px; font-size: 13px; }
.who .muted { margin-top: 2px; font-size: 13px; }

.stats { flex: none; display: flex; gap: 4px; padding-left: 20px; border-left: 1px solid var(--line); }
.stats > * { display: flex; flex-direction: column; align-items: center; gap: 2px; min-width: 72px; padding: 4px 8px; border-radius: 8px; text-decoration: none; color: inherit; }
.stats b { font-size: 20px; font-variant-numeric: tabular-nums; }
.stats span { font-size: 12px; color: var(--sub); white-space: nowrap; }
.stats a:hover { background: var(--fill); }
.stats a:hover b { color: var(--accent); }

.bottom { margin-top: 28px; text-align: right; }
@media (max-width: 720px) { .profile { flex-wrap: wrap; } .stats { border-left: none; padding-left: 0; width: 100%; justify-content: space-around; } }
@media(max-width: 560px) {
  .who { flex-basis: 100%; }
  .stats { flex-wrap: wrap; }
  .nick { max-width: 72%; }
}
</style>
