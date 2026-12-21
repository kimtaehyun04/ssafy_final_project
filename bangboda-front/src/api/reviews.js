import { http } from './http.js'

export async function getMyReviewVisits(filter = 'ALL') {
  const { data } = await http.get('/members/me/visits', { params: { filter } })
  return data
}

export async function publishReview(body) {
  const { data } = await http.post('/reviews', body)
  return data
}

export async function updateReview(reviewId, body) {
  const { data } = await http.put(`/reviews/${reviewId}`, body)
  return data
}

export async function unpublishReview(reviewId) {
  await http.delete(`/reviews/${reviewId}`)
}

export async function getHouseReviews(houseId, sort = 'LATEST') {
  const { data } = await http.get(`/houses/${houseId}/reviews`, { params: { sort } })
  return data
}
