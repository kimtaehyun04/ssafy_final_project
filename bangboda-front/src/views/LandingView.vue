<script setup>
import {ref, onMounted, onUnmounted} from 'vue'

import film from '../assets/landing/home.mp4'

const video = ref(null)
const paused = ref(true)
const failed = ref(false)
const started = ref(false)
async function play() {
  try { await video.value.play() }
  catch { paused.value = true }
}
const story = ref(null)
const chapters = [
  {photo:'town', alt:'노을 아래 불이 들어온 서울의 골목', lines:['처음 걷는 이 골목이','언제쯤 익숙한 집 앞이 될까.']},
  {photo:'window', alt:'창가의 나무 의자에 비치는 햇살', lines:['햇살이 가장 오래 머무는 곳에','내가 고른 의자를 두고,']},
  {photo:'room', alt:'창밖을 바라보는 사람과 작은 방', lines:['하루의 끝에 돌아와','가장 나답게 쉬는 곳.','나의 첫 방.']}
]
let observer
onMounted(() => {
  import('./HomeView.vue') // 매물 찾기 화면을 미리 받아 둠 → 누르자마자 넘어감
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return
  play()
  if (!('IntersectionObserver' in window)) return
  observer = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (!entry.isIntersecting) {
        entry.target.classList.toggle('from-top', entry.boundingClientRect.top < 0)
        entry.target.classList.add('waiting')
      } else if (entry.intersectionRatio >= 0.12) {
        entry.target.classList.remove('waiting')
      }
    }
  }, {rootMargin: '-1px 0px', threshold: [0, 0.12]})
  for (const element of story.value.querySelectorAll('.photo, .verse')) {
    element.classList.add('waiting')
    observer.observe(element)
  }
})
onUnmounted(() => observer?.disconnect())
function readStory() {
  story.value.scrollIntoView({behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'})
}
</script>

<template>
  <div class="cover">
    <div class="scene"></div>
    <video ref="video" class="film" :class="{started}" :src="film" muted loop playsinline
      preload="none" aria-hidden="true" @playing="started=true; paused=false"
      @pause="paused=true" @error="failed=true; started=false"></video>
    <div class="lines"></div>

    <div class="titleblock">
      <h1>A Room of My Own</h1>
      <p>첫 독립, 나만의 온도로</p>
    </div>
    <button v-if="!failed" class="pause" @click="paused ? play() : video.pause()" :aria-label="paused?'배경 재생':'배경 멈춤'">{{paused?'▷':'Ⅱ'}}</button>
    <button class="down" @click="readStory">( Scroll Down )</button>
    <RouterLink to="/houses" class="preview">
      <div class="photo room"></div>
      <span>내 방 찾기 <i>→</i></span>
    </RouterLink>
  </div>
  <section ref="story" aria-label="방보다 소개">
    <div v-for="chapter in chapters" :key="chapter.photo" class="story">
      <div class="photo" :class="chapter.photo" role="img" :aria-label="chapter.alt"></div>
      <div class="paper">
        <div class="verse">
          <p v-for="line in chapter.lines" :key="line">{{line}}</p>
        </div>
        <RouterLink v-if="chapter.photo==='room'" to="/houses">내 방 찾기　⟶</RouterLink>
      </div>
    </div>
  </section>
</template>

<style scoped>
a{text-decoration:none}
.pause,.down{min-height:38px}
.cover,.story{height:100vh;height:100svh;min-height:500px;position:relative;overflow:hidden;font-family:Georgia,'Times New Roman',Batang,serif}
.cover{color:white;background:#24211c;--edge:3vw}
.scene,.lines,.cover:after{position:absolute;inset:0;pointer-events:none}
.scene,.photo{container-type:size;overflow:hidden;position:relative}
.scene{position:absolute}
.scene:before,.photo:before{content:'';position:absolute;inset:0;background-image:url('../assets/landing/seoul.png');background-position:70% top;background-size:max(100%,202cqh) auto;background-repeat:no-repeat}
.room:before{background-position:88% bottom}
.film{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:0;transition:opacity .5s}
.film.started{opacity:1;filter:brightness(.79)}
.lines{z-index:1;inset:0 var(--edge);background:linear-gradient(90deg,#ffffff22 1px,transparent 1px) 0 0/16.66667% 100%,linear-gradient(transparent 50%,#ffffff20 50%,transparent calc(50% + 1px));border-right:1px solid #ffffff22}
.titleblock,.preview,.down,.pause{position:absolute;z-index:2}
.preview span{display:flex;align-items:center;gap:12px}
.paper a:hover{text-decoration:underline}
i{display:inline-grid;place-items:center;width:1.8em;height:1.8em;background:white;color:#201e19;border-radius:3px;font:normal 16px Arial}
.titleblock{top:50%;left:0;width:100%;text-align:center;transform:translateY(-50%);text-shadow:0 2px 20px #16140f60}
.titleblock h1{font:400 5.2vw/1 Georgia,'Times New Roman',serif;letter-spacing:-.035em;margin:0}
.titleblock p{font:400 clamp(15px,1.23vw,26px) Batang,serif;letter-spacing:.22em;margin:3.8vh 0 0}
.preview{right:var(--edge);bottom:5vh;width:clamp(182px,15.66vw,370px);background:#fffdf7;color:#221c16;border-radius:6px;padding:6px 6px 0}
.preview .photo{aspect-ratio:1.86}
.preview span{justify-content:center;padding:10px 0;font:600 14px 'Malgun Gothic',sans-serif}
.preview i{background:#261e18;color:white;transition:transform .3s}
.preview:hover i{transform:translateX(5px)}
.down,.pause{bottom:4vh;background:none;border:none;font:normal 16px Georgia,serif;color:white}
.down{left:50%;transform:translateX(-50%);white-space:nowrap}
.pause{left:var(--edge);border:1px solid #ffffff85;border-radius:100%;width:38px;padding:0;display:grid;place-items:center}
.story{display:grid;grid-template-columns:66% 34%;background:#f6f3eb;color:#332a20}
.window:before{background:url('../assets/landing/window.jpg') center/cover no-repeat}
@media(min-width:801px){
  .story:nth-child(even){grid-template-columns:34% 66%}
  .story:nth-child(even) .paper{grid-area:1 / 1}
}
@media(prefers-reduced-motion:no-preference){
  .story .photo,.verse{transition:opacity 1.15s ease,transform 1.45s cubic-bezier(.2,.7,.2,1)}
  .story .photo:before{transition:transform 2s cubic-bezier(.2,.7,.2,1)}
  .story .waiting{opacity:0;transform:translateY(38px)}
  .story .waiting.from-top{transform:translateY(-38px)}
  .story .waiting,.story .photo.waiting:before{transition:none}
  .story .photo.waiting:before{transform:scale(1.06)}
  .verse{transition-delay:.2s}
}
.paper{display:grid;place-items:center;position:relative;background-image:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence baseFrequency='.8' numOctaves='3' stitchTiles='stitch'/%3E%3C/filter%3E%3Cpath fill='%23000' opacity='.13' filter='url(%23n)' d='M0 0h160v160H0z'/%3E%3C/svg%3E")}
.verse{writing-mode:vertical-rl;font:400 min(1.45vw,3vh) / 2.5 Batang,serif;letter-spacing:.17em;white-space:nowrap}
.verse p{margin:0}
.paper a{position:absolute;bottom:8%;border-bottom:1px solid;padding:0 0 8px}
@media(max-width:800px){
.cover{--edge:6vw}.titleblock{top:43%}.titleblock h1{font-size:10vw}.titleblock p{margin-top:24px}
.preview{width:146px;bottom:12vh}.preview span{padding:7px 0;font-size:13px}
.story{grid-template-columns:100%;grid-template-rows:50% 50%}.verse{writing-mode:horizontal-tb;font-size:clamp(15px,3.8vw,21px);line-height:2.1;letter-spacing:.04em;text-align:center;margin-bottom:42px}
.scene:not(.room):before{background-position:83% top}
}
@media(prefers-reduced-motion:reduce){.film{transition:none}}
</style>

