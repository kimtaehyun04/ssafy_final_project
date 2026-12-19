import { http } from './http.js'

export async function requestAnalysis(visitId) {
  const { data } = await http.post('/visits/' + visitId + '/analyses')
  return data
}

export async function getAnalysis(analysisId) {
  const { data } = await http.get('/analyses/' + analysisId)
  return data
}
