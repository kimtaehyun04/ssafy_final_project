// 플랜 API (#9~#17)
import { http } from './http.js'

// #9 내 플랜 목록
export async function getPlans() {
  const { data } = await http.get('/plans')
  return data
}

// #11 플랜 상세
export async function getPlan(planId) {
  const { data } = await http.get('/plans/' + planId)
  return data
}

// #10 플랜 생성
export async function createPlan(body) {
  const { data } = await http.post('/plans', body)
  return data
}

// #12 플랜 수정
export async function updatePlan(planId, body) {
  const { data } = await http.put('/plans/' + planId, body)
  return data
}

// #13 플랜 삭제
export async function deletePlan(planId) {
  await http.delete('/plans/' + planId)
}

// #14 담은 매물 비교·추천
export async function getPlanHouseRankings(planId, sort = 'RECOMMEND') {
  const { data } = await http.get(`/plans/${planId}/houses`, {
    params: { sort },
  })
  return data
}

// #15 플랜 조건에 맞는 매물
export async function getMatchingHouses(planId, params) {
  const { data } = await http.get(`/plans/${planId}/matching-houses`, { params })
  return data
}

// #16 플랜에 매물 담기
export async function saveHouse(planId, houseId) {
  const { data } = await http.post(`/plans/${planId}/houses`, { houseId })
  return data
}

// #17 플랜에서 매물 빼기
export async function removeHouse(planId, houseId) {
  await http.delete(`/plans/${planId}/houses/${houseId}`)
}