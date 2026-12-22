// =============================================================
// 라우터: 와이어프레임(12/04) 화면 → 주소
//   meta.requiresAuth: true  = 로그인해야 들어갈 수 있는 화면
//   (명세 AUTH-01: 매물 검색·상세·후기 조회는 비로그인 허용, 담기·플랜·기록부터 로그인 필요)
// =============================================================
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import { setSessionExpiredHandler } from '../api/http.js'

const routes = [
  // ---- 로그인 없이 볼 수 있는 화면 ----
  { path: '/', name: 'home', component: () => import('../views/LandingView.vue') },
  { path: '/houses', name: 'houses', component: () => import('../views/HomeView.vue') }, // 매물 검색(목록+지도)
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { guestOnly: true } }, // login
  { path: '/houses/:houseId', name: 'house-detail', component: () => import('../views/HouseDetailView.vue'), props: true }, // listing-detail

  // ---- 로그인 필요 ----
  { path: '/nickname', name: 'nickname', component: () => import('../views/NicknameView.vue'), meta: { requiresAuth: true } }, // 첫 로그인 닉네임 입력 (MEM-01)
  { path: '/plans', name: 'plans', component: () => import('../views/PlanListView.vue'), meta: { requiresAuth: true } }, // plans
  { path: '/plans/new', name: 'plan-new', component: () => import('../views/PlanFormView.vue'), meta: { requiresAuth: true } }, // plan-new
  { path: '/plans/:planId/edit', name: 'plan-edit', component: () => import('../views/PlanFormView.vue'), props: true, meta: { requiresAuth: true } }, // plan-new(수정)
  { path: '/plans/:planId', name: 'plan-detail', component: () => import('../views/PlanDetailView.vue'), props: true, meta: { requiresAuth: true } }, // plan-detail
  { path: '/visits/:visitId', name: 'visit-record', component: () => import('../views/VisitRecordView.vue'), props: true, meta: { requiresAuth: true } }, // visit-record
  { path: '/analyses/:analysisId', name: 'ai-review', component: () => import('../views/AiReviewView.vue'), props: true, meta: { requiresAuth: true } }, // ai-review
  { path: '/mypage', name: 'mypage', component: () => import('../views/MyPageView.vue'), meta: { requiresAuth: true } }, // mypage

  // ---- 없는 주소 ----
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('../views/NotFoundView.vue') },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

// ---- 화면 이동 전 검사(가드) ----
router.beforeEach(async (to) => {
  const auth = useAuthStore()

  // 앱을 처음 열었을 때 1번만: Refresh 쿠키로 로그인 상태 복구 시도
  await auth.init()

  // 로그인 필요한 화면인데 로그인 안 됨 → 로그인 화면으로 (다녀와서 원래 화면으로 돌아오도록 redirect 저장)
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 이미 로그인했는데 로그인 화면으로 가려 함 → 홈으로
  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }

  // 첫 로그인이라 닉네임이 없으면 → 닉네임 입력 화면부터
  if (auth.needsNickname && to.meta.requiresAuth && to.name !== 'nickname') {
    return { name: 'nickname', query: { redirect: to.fullPath } }
  }
})

// 재발급까지 실패(Refresh 만료)하면 로그인 화면으로 보내기
setSessionExpiredHandler(() => {
  const current = router.currentRoute.value
  if (current.name !== 'login') {
    router.push({ name: 'login', query: { redirect: current.fullPath } })
  }
})

export default router
