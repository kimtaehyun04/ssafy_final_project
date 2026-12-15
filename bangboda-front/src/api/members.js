// 회원 API (#2, #3, #4)
import { http } from './http.js'

// #2 GET /api/members/me → { id, nickname, email, joinedAt, planCount, visitCount, publicReviewCount }
export async function getMe() {
  const { data } = await http.get('/members/me')
  return data
}

// #3 PATCH /api/members/me  { nickname } (1~30자) → #2 와 같은 형태
export async function updateNickname(nickname) {
  const { data } = await http.patch('/members/me', { nickname })
  return data
}

// #4 DELETE /api/members/me → 204
export async function withdraw() {
  await http.delete('/members/me')
}
