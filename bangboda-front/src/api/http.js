// =============================================================
// axios 공통 설정
//  - 모든 API 요청은 이 파일의 `http` 를 써서 보냅니다.
//  - 하는 일 3가지
//    1) baseURL(.env 의 VITE_API_BASE_URL) 자동으로 붙이기
//    2) 요청마다 Authorization: Bearer {accessToken} 헤더 붙이기
//    3) 401(토큰 만료)이 오면 → 재발급(#1-1) → 원래 요청 다시 보내기
// =============================================================
import axios from 'axios'
import { useAuthStore } from '../stores/auth.js'

const baseURL = import.meta.env?.VITE_API_BASE_URL ?? 'http://localhost:8080/api'

// 일반 API 용
export const http = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true, // Refresh 토큰 쿠키(HttpOnly)를 같이 보내기 위해 필요
})

// 인증 API(로그인·재발급) 전용. 아래 "401 → 재발급" 처리를 타지 않게 따로 만듭니다.
// (재발급 요청이 401 → 또 재발급 → ... 무한 반복을 막기 위해)
export const authHttp = axios.create({
  baseURL,
  timeout: 10000,
  withCredentials: true,
})

// ---- 1) 요청 보내기 직전: Access 토큰을 헤더에 붙이기 ----
http.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.accessToken) {
    config.headers.Authorization = `Bearer ${auth.accessToken}`
  }
  return config
})

// ---- 로그인이 완전히 풀렸을 때(재발급 실패) 할 일 ----
// 라우터를 여기서 바로 import 하면 파일끼리 서로 물고 물리므로,
// router/index.js 에서 "로그인 화면으로 보내는 함수"를 등록해 둡니다.
let onSessionExpired = () => {}
export function setSessionExpiredHandler(fn) {
  onSessionExpired = fn
}

// ---- 2) 응답 받은 직후: 401 이면 재발급 후 한 번만 재시도 ----
http.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config
    const status = error.response?.status

    // 401 이고, 아직 재시도 안 한 요청이면 → 재발급 시도
    // (서버 code 는 보통 TOKEN_EXPIRED. 혹시 다른 401 코드여도 한 번은 재발급을 시도합니다)
    if (status === 401 && original && !original._retried) {
      original._retried = true
      const auth = useAuthStore()
      try {
        const sentToken = original.headers.Authorization?.replace('Bearer ', '')
        // 내가 보낸 토큰과 지금 토큰이 다르면 = 다른 요청이 이미 재발급해 둠 → 재발급 없이 바로 재시도
        if (!auth.accessToken || auth.accessToken === sentToken) {
          await auth.refresh() // 여러 요청이 동시에 401 나도 재발급은 1번만 (stores/auth.js 참고)
        }
        original.headers.Authorization = `Bearer ${auth.accessToken}`
        return http(original) // 원래 요청 다시 보내기
      } catch {
        // Refresh 도 만료·없음(INVALID_REFRESH_TOKEN) → 다시 로그인해야 함
        auth.clear()
        onSessionExpired()
      }
    }
    return Promise.reject(toApiError(error))
  },
)

// ---- 에러 모양 통일 ----
// 서버 에러 형식: { "code": "PLAN_NOT_FOUND", "message": "플랜을 찾을 수 없어요." }
// 화면에서는 err.status / err.code / err.message 만 보면 됩니다.
export function toApiError(error) {
  const data = error.response?.data
  const apiError = new Error(data?.message ?? '서버와 통신하지 못했어요. 잠시 후 다시 시도해 주세요.')
  apiError.status = error.response?.status ?? 0 // 0 = 서버가 꺼져 있거나 네트워크 문제
  apiError.code = data?.code ?? 'NETWORK_ERROR'
  apiError.cause = error
  return apiError
}
