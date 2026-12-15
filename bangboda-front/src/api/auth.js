// 인증 API (REST API 명세 v1.2 #1, #1-1, #1-2)
// 성공 응답은 감싸지 않고 데이터 그대로 옵니다. (명세 "응답 감싸기: 하지 않음")
import { http, authHttp, toApiError } from './http.js'

// #1 POST /api/auth/google  → { accessToken, isNewMember, member: { id, nickname, email } }
export async function loginWithGoogle(idToken) {
  try {
    const { data } = await authHttp.post('/auth/google', { idToken })
    return data
  } catch (e) {
    throw toApiError(e)
  }
}

// #1-1 POST /api/auth/refresh  (Body 없음, 쿠키가 자동으로 감) → { accessToken }
export async function refreshAccessToken() {
  try {
    const { data } = await authHttp.post('/auth/refresh')
    return data
  } catch (e) {
    throw toApiError(e)
  }
}

// #1-2 POST /api/auth/logout  → 204
export async function logout() {
  await http.post('/auth/logout')
}
