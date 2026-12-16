import { http } from './http.js'

export async function getVisit(visitId) {
  const { data } = await http.get('/visits/' + visitId)
  return data
}

export async function updateVisit(visitId, changes) {
  const { data } = await http.put('/visits/' + visitId, changes)
  return data
}

export async function deleteVisit(visitId) {
  await http.delete('/visits/' + visitId)
}
