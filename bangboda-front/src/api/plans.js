// 플랜 API (#9~#13, #15~#17)
import { http } from './http.js'

// #9 내 플랜 목록 → [ { id, name, summary, houseCount, visitedCount, analyzedCount, top, nextTodo } ]
export async function getPlans() {
  const { data } = await http.get('/plans')
  return data
}

// #11 플랜 하나 → { id, name, withPet, moveInDate, requiredConditions, weights, createdAt }
export async function getPlan(planId) {
  const { data } = await http.get('/plans/' + planId)
  return data
}

// #10 만들기 → { id }
export async function createPlan(body) {
  const { data } = await http.post('/plans', body)
  return data
}

// #12 수정 → { id }
export async function updatePlan(planId, body) {
  const { data } = await http.put('/plans/' + planId, body)
  return data
}

// #13 삭제 → 204
export async function deletePlan(planId) {
  await http.delete('/plans/' + planId)
}

// #15 이 플랜 조건에 맞는 매물 → { totalCount, page, size, items }
export async function getMatchingHouses(planId, params) {
  const { data } = await http.get(`/plans/${planId}/matching-houses`, { params })
  return data
}

// #16 담기 → { planHouseId, label }
export async function saveHouse(planId, houseId) {
  const { data } = await http.post(`/plans/${planId}/houses`, { houseId })
  return data
}

// #17 빼기 → 204
export async function removeHouse(planId, houseId) {
  await http.delete(`/plans/${planId}/houses/${houseId}`)
}
