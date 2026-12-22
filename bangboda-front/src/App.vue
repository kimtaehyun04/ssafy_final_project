<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import AppHeader from './components/AppHeader.vue'

// 홈 ↔ 다른 화면: 홈 사진이 블라인드처럼 위로 걷히고, 그 아래에 새 화면이 이미 와 있음 (돌아올 땐 반대로 내려옴)
// 브라우저의 View Transitions 기능 사용: 이동 전 화면을 사진으로 찍어 두고, 새 화면과 겹쳐서 움직여 줌
// 이 기능이 없는 오래된 브라우저는 아래 'page' 짧은 전환을 씀
const canCurtain = 'startViewTransition' in document
const curtain = ref(false)
let arrived = () => {} // 새 화면으로 바뀌었다고 알려 주는 함수

const wait = (ms) => new Promise((done) => setTimeout(done, ms))
const router = useRouter()

router.beforeEach((to, from) => {
  curtain.value = canCurtain && !!from.name && to.name !== from.name && [to.name, from.name].includes('home')
})

// 새 화면 파일까지 다 받은 뒤, 바뀌기 바로 직전에 시작 → 빈 화면이 보이지 않음
router.beforeResolve((to) => {
  if (!curtain.value) return
  const root = document.documentElement
  root.dataset.curtain = to.name === 'home' ? 'down' : 'up'
  // 홈을 아래로 내려서 메뉴가 안 보이면, 메뉴가 먼 위쪽에서 날아오지 않고 제자리에서 나타나게 함
  root.toggleAttribute('data-menu-away', to.name !== 'home' && scrollY > 60)
  return new Promise((go) => {
    document.startViewTransition(async () => {
      const changed = new Promise((done) => { arrived = done })
      root.removeAttribute('data-menu-away')
      go()
      await changed
      await wait(0) // 맨 위로 스크롤될 때까지
      // 매물 목록이 오면 채워진 채로 시작. 늦어도 0.2초만 기다림
      for (let t = 0; t < 200 && document.querySelector('main [aria-busy="true"]'); t += 20) await wait(20)
    })
  })
})
router.afterEach(() => arrived())
</script>

<template>
  <AppHeader />
  <RouterView v-slot="{ Component, route }">
    <!-- 홈을 드나들 때는 위의 블라인드 전환이 대신하므로 Vue 전환은 끔 -->
    <Transition name="page" mode="out-in" :css="!curtain">
      <!-- main을 화면마다 따로 만들어서, 나가는 홈 화면이 .page 폭으로 찌그러지지 않게 함 -->
      <main :key="route.name" :class="{ page: route.name !== 'home', wide: route.name === 'houses' }">
        <component :is="Component" />
      </main>
    </Transition>
  </RouterView>
</template>

<style scoped>
/* 매물 찾기: 바탕이 화면 끝까지. 파란색 대신 먹색을 이 화면에서만 씀 */
.page.wide {
  max-width: none; min-height: calc(100vh - 60px); padding: 0;
  --text: #1b1b1b; --sub: #5c5c5c; --line: #e3e3e3; --fill: #f4f4f4;
  --blue: #1b1b1b; --blue-soft: #f4f4f4;
  color: var(--text); background: #fff;
}

@media (prefers-reduced-motion: no-preference) {
  /* 홈이 아닌 화면끼리: 짧게 겹쳐 사라짐 */
  .page-leave-active { transition: opacity .15s ease; }
  .page-leave-to { opacity: 0; }
  .page-enter-active { transition: opacity .25s ease, transform .3s ease; }
  .page-enter-from { opacity: 0; transform: translateY(8px); }
  .page-enter-from.wide { transform: none; } /* 검색 줄이 메뉴에서 떨어져 보이지 않게 */
}
</style>

<!-- 화면 전체에 걸리는 효과라 scoped 없이 씀 -->
<style>
/* 움직임 줄이기를 켠 사람: 움직이지 않고 겹쳐서 바뀌기만 함 */
::view-transition-group(*), ::view-transition-old(*), ::view-transition-new(*) { animation-duration: .2s; }

@media (prefers-reduced-motion: no-preference) {
  /* 부드럽게 출발해서 부드럽게 멈춤 */
  ::view-transition-group(*), ::view-transition-old(root), ::view-transition-new(root) {
    animation-duration: .8s; animation-timing-function: cubic-bezier(.645, .045, .355, 1); animation-fill-mode: both;
  }
  ::view-transition-old(root), ::view-transition-new(root) { mix-blend-mode: normal; }

  /* 홈 사진 쪽: 아래 끝을 흐리게 풀어서, 어두운 사진과 밝은 화면 사이에 딱 잘린 선이 없음 */
  [data-curtain='up']::view-transition-old(root), [data-curtain='down']::view-transition-new(root) {
    z-index: 1; mask: linear-gradient(#000 72%, transparent) no-repeat top / 100% 100%;
  }
  [data-curtain='up']::view-transition-old(root) { animation: curtain-up .8s cubic-bezier(.645, .045, .355, 1) both, soft-edge .3s linear both; }
  [data-curtain='up']::view-transition-new(root) { animation-name: under-up; }
  [data-curtain='down']::view-transition-new(root) { animation: curtain-down .8s cubic-bezier(.645, .045, .355, 1) both, soft-edge .3s linear .5s reverse both; }
  [data-curtain='down']::view-transition-old(root) { animation-name: under-down; }

  /* 로고·메뉴는 사라지지 않고 제자리로 미끄러짐. 글자색은 사진 끝이 메뉴를 지날 때 바뀜 */
  ::view-transition-old(logo), ::view-transition-new(logo),
  ::view-transition-old(nav), ::view-transition-new(nav) { height: 100%; animation-duration: .12s; animation-delay: .46s; }
  [data-curtain='down']::view-transition-old(logo), [data-curtain='down']::view-transition-new(logo),
  [data-curtain='down']::view-transition-old(nav), [data-curtain='down']::view-transition-new(nav) { animation-delay: .2s; }
}
[data-menu-away] .header :is(.logo, nav) { view-transition-name: none !important; }

/* mask 크기 140% = 흐린 부분이 화면 밖에 있음(또렷한 사진) → 100% = 아래쪽이 흐려짐 */
@keyframes soft-edge { from { mask-size: 100% 140%; } }
@keyframes curtain-up { to { transform: translateY(-100%); } }
@keyframes curtain-down { from { transform: translateY(-100%); } }
@keyframes under-up { from { transform: translateY(14vh); } }
@keyframes under-down { to { transform: translateY(14vh); } }
</style>
