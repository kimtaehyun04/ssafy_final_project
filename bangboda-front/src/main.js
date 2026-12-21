import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
// 글꼴: Windows 기본 글꼴(맑은 고딕)이 흐려 보여서 Pretendard를 앱에 같이 넣음 (npm install pretendard)
import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'
import './style.css'

const app = createApp(App)
app.use(createPinia()) // 1) Pinia 먼저 (라우터 가드가 auth 스토어를 씀)
app.use(router) // 2) 라우터
app.mount('#app')
