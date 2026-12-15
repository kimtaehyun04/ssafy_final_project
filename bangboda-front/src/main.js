import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import './style.css'

const app = createApp(App)
app.use(createPinia()) // 1) Pinia 먼저 (라우터 가드가 auth 스토어를 씀)
app.use(router) // 2) 라우터
app.mount('#app')
