// =============================================================
// 로그인 상태 보관소 (Pinia)
//  - accessToken 은 "메모리(이 스토어)"에만 둡니다. localStorage 에 넣지 않아요. (명세 공통 규칙)
//    그래서 새로고침하면 사라지는데, 그때는 init() 이 Refresh 쿠키로 자동 재발급합니다.
//  - Refresh 토큰은 HttpOnly 쿠키라 자바스크립트에서 보이지도 않고, 만질 필요도 없어요.
// =============================================================
import { defineStore } from 'pinia'
import * as authApi from '../api/auth.js'
import * as membersApi from '../api/members.js'

let refreshPromise = null // 재발급이 진행 중이면 그 약속(Promise)을 같이 기다리게 함

export const useAuthStore = defineStore('auth', {
  state: () => ({
    accessToken: null,
    member: null, // { id, nickname, email, ... }
    initialized: false, // 앱 처음 열 때 재발급 시도를 끝냈는지
  }),

  getters: {
    isLoggedIn: (state) => !!state.accessToken,
    needsNickname: (state) => !!state.accessToken && !!state.member && !state.member.nickname,
  },

  actions: {
    // Google 버튼에서 받은 ID 토큰으로 로그인 (#1)
    async loginWithGoogle(idToken) {
      const data = await authApi.loginWithGoogle(idToken)
      this.accessToken = data.accessToken
      this.member = data.member
      return data // isNewMember 는 화면에서 사용
    },

    // Access 재발급 (#1-1). 동시에 여러 번 불려도 서버에는 1번만 요청합니다.
    // (Refresh 는 "회전"이라 두 번 쓰면 재사용으로 걸려 강제 로그아웃되기 때문에 중요!)
    refresh() {
      if (!refreshPromise) {
        refreshPromise = authApi
          .refreshAccessToken()
          .then((data) => {
            this.accessToken = data.accessToken
            return data.accessToken
          })
          .finally(() => {
            refreshPromise = null
          })
      }
      return refreshPromise
    },

    // 앱을 처음 열었을 때 1번: Refresh 쿠키가 살아 있으면 로그인 상태로 복구
    async init() {
      if (this.initialized) return
      try {
        await this.refresh()
        this.member = await membersApi.getMe()
      } catch {
        this.clear() // 쿠키가 없거나 만료 → 그냥 비로그인 상태
      } finally {
        this.initialized = true
      }
    },

    async fetchMe() {
      this.member = await membersApi.getMe()
      return this.member
    },

    // 로그아웃 (#1-2): 서버 요청이 실패해도 화면에서는 로그아웃 처리
    async logout() {
      try {
        await authApi.logout()
      } catch {
        /* 무시 */
      } finally {
        this.clear()
      }
    },

    clear() {
      this.accessToken = null
      this.member = null
    },
  },
})
