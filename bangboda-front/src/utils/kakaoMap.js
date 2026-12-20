// 카카오 지도 SDK를 필요할 때 1번만 불러오기
// .env 의 VITE_KAKAO_JS_KEY = 카카오 개발자 콘솔 > 내 애플리케이션 > 앱 키 > "JavaScript 키"
// (배치에서 쓴 REST API 키와 다른 키! 플랫폼 > Web 에 http://localhost:5173 등록도 필요)
let loading = null

export function loadKakaoMap() {
  if (window.kakao?.maps?.LatLng) return Promise.resolve(window.kakao) // 이미 불러옴
  if (loading) return loading // 불러오는 중이면 같이 기다리기

  const key = import.meta.env.VITE_KAKAO_JS_KEY
  if (!key) return Promise.reject(new Error('VITE_KAKAO_JS_KEY가 없어서 지도를 못 띄워요.'))

  loading = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    // autoload=false: 스크립트를 받은 뒤 kakao.maps.load()로 직접 준비시킴
    script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${key}&autoload=false`
    script.onload = () => window.kakao.maps.load(() => resolve(window.kakao))
    script.onerror = () => {
      loading = null
      reject(new Error('카카오 지도를 불러오지 못했어요. 키와 등록한 도메인을 확인해 주세요.'))
    }
    document.head.appendChild(script)
  })
  return loading
}
