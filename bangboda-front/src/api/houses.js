// 매물 API (#5~#7) - 로그인 없이도 됨
import { http } from './http.js'

// 값이 비어 있는 조건은 빼고 보내기 (빈 칸 = 상관없음)
function clean(params) {
  return Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''))
}

// #5 검색 → { totalCount, page, size, items }
export async function searchHouses(params) {
  const { data } = await http.get('/houses', { params: clean(params) })
  return data
}

// #6 개수 → { totalCount }
export async function countHouses(params) {
  const { data } = await http.get('/houses/count', { params: clean(params) })
  return data.totalCount
}

// #7 상세 (planId를 주면 플랜 조건 비교 planMatch도 옴)
export async function getHouse(houseId, planId) {
  const { data } = await http.get('/houses/' + houseId, { params: clean({ planId }) })
  return data
}
