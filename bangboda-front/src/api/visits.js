import { http } from './http.js'

// #18 방문 기록 생성
export async function createVisit(planHouseId, visitedOn) {
  const { data } = await http.post('/visits', { planHouseId, visitedOn })
  return data
}

// #19 방문 기록 상세 조회
export async function getVisit(visitId) {
  const { data } = await http.get('/visits/' + visitId)
  return data
}

// #20 방문 기록 저장
export async function updateVisit(visitId, changes) {
  const { data } = await http.put('/visits/' + visitId, changes)
  return data
}

// #21 방문 기록 삭제
export async function deleteVisit(visitId) {
  await http.delete('/visits/' + visitId)
}

export async function uploadVisitPhoto(visitId, file, aiConsent) {
  const form = new FormData()
  form.append('file', file)
  form.append('aiConsent', String(aiConsent))
  const { data } = await http.post(`/visits/${visitId}/photos`, form)
  return data
}

export async function getVisitPhoto(visitId, photoId, signal) {
  const { data } = await http.get(`/visits/${visitId}/photos/${photoId}`, {
    responseType: 'blob',
    signal,
  })
  return data
}

export async function deleteVisitPhoto(visitId, photoId) {
  await http.delete(`/visits/${visitId}/photos/${photoId}`)
}
