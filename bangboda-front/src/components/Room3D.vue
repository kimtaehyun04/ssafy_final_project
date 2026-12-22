<script setup>
// 방 3D 미리보기 (three.js)
// roomLayout.js가 만든 예시 배치(칸·벽·문·창문·가구)를 세워서 보여 줌
//
// 참고한 서비스
// - 직방 3D 단지투어: 시간대·계절별 일조량 → [햇빛] 창 방향·계절·시각을 고르면 창으로 드는 햇빛을 그림
// - 직방·네이버 VR 홈투어: 집 안을 둘러보기 → [방 안에서 보기] 눈높이 1.6m에서 둘러봄
// - 건설사 VR 길이 측정 → [길이 재기] 바닥 두 점을 찍으면 거리 표시
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import * as THREE from 'three'
import { OrbitControls } from 'three/addons/controls/OrbitControls.js'
import { CSS2DObject, CSS2DRenderer } from 'three/addons/renderers/CSS2DRenderer.js'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { EffectComposer } from 'three/addons/postprocessing/EffectComposer.js'
import { RenderPass } from 'three/addons/postprocessing/RenderPass.js'
import { GTAOPass } from 'three/addons/postprocessing/GTAOPass.js'
import { OutputPass } from 'three/addons/postprocessing/OutputPass.js'
import { makeLayout } from '../utils/roomLayout.js'
import { MAT, box, flat, floorMaterial, furniture, wallMaterial } from '../utils/roomModels.js'
import { FACINGS, SEASONS, directSunHours, relativeAngle, sunAt } from '../utils/sun.js'

const props = defineProps({ house: { type: Object, required: true } })

const stage = ref(null)          // 3D가 그려질 <div>
const error = ref('')
const lowWalls = ref(false)      // 벽 낮추기 (속 보기 쉽게)
const mode = ref('outside')      // outside(밖에서) | inside(방 안에서)
const insideRoom = ref(0)        // 방 안에서 볼 때 어느 칸인지 (rooms 번호)
const measuring = ref(false)     // 길이 재기 켜짐
const measured = ref(null)       // 잰 길이 (m)

// 햇빛 설정: 기본값 = 남향, 지금 계절, 오후 1시
const month = new Date().getMonth() + 1
const sun = reactive({
  facing: 'S',
  season: month >= 11 || month <= 2 ? 'WINTER' : month >= 5 && month <= 8 ? 'SUMMER' : 'SPRING',
  hour: 13,
})

const layout = computed(() => makeLayout(props.house))
const rooms = computed(() => layout.value.rooms.map((r, i) => ({ ...r, i })).filter((r) => r.name && r.w > 1.2))
const sunNow = computed(() => sunAt(SEASONS[sun.season].day, sun.hour))
const sunHours = computed(() => directSunHours(SEASONS[sun.season].day, FACINGS[sun.facing].bearing))
const hourText = computed(() => {
  const h = Math.floor(sun.hour)
  const m = Math.round((sun.hour % 1) * 60)
  return `${h < 12 ? '오전' : '오후'} ${h > 12 ? h - 12 : h}시${m ? ` ${m}분` : ''}`
})

let renderer, labelRenderer, scene, camera, controls, observer
let sunLight, hemi
let model                        // 집 한 채 (다시 지을 때 통째로 지움)
let floors = []                  // 길이 재기에서 클릭이 닿을 바닥들
let measureGroup                 // 길이 재기 점·선·글자
let measurePoints = []
let roomLabels = []              // 칸 이름표들 (방 안에서 볼 땐 숨김)
let person                       // 키 170cm 사람 (방 안에서 볼 땐 숨김)
let roof, ceilingLights, outdoors // 천장·천장등·창밖 (방 안에서 볼 때만 보임)
let composer                     // 화면 후처리: 구석·틈의 그늘(AO) 넣기
// 배경: 밖에서 볼 땐 연한 종이색, 방 안에서 볼 땐 창밖 하늘(위는 파랗고 아래는 뿌옇게)
const PLAIN = new THREE.Color(0xf4f2ee)
const SKY = (() => {
  const c = document.createElement('canvas')
  c.width = 2
  c.height = 256
  const g = c.getContext('2d')
  const grad = g.createLinearGradient(0, 0, 0, 256)
  grad.addColorStop(0, '#9fc0e0')
  grad.addColorStop(0.6, '#d6e3ee')
  grad.addColorStop(1, '#eef1f2')
  g.fillStyle = grad
  g.fillRect(0, 0, 2, 256)
  const t = new THREE.CanvasTexture(c)
  t.colorSpace = THREE.SRGBColorSpace
  return t
})()
const HIDDEN = new THREE.MeshBasicMaterial({ colorWrite: false, depthWrite: false })  // 안 보이는데 그림자만 만드는 재료

const WALL_H = 2.4               // 천장 높이 2.4m
const DOOR_H = 2.1
const STEP = 0.1                 // 현관 단차 10cm
const PYEONG = 3.3058


// ---- 처음 한 번: 무대(장면·카메라·조명) 준비 ----
onMounted(() => {
  try {
    const el = stage.value
    renderer = new THREE.WebGLRenderer({ antialias: true })
    renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
    renderer.shadowMap.enabled = true
    renderer.shadowMap.type = THREE.PCFSoftShadowMap
    renderer.toneMappingExposure = 1.15
    renderer.toneMapping = THREE.NeutralToneMapping   // 사진처럼 밝은 곳·어두운 곳을 자연스럽게 (흰색은 흰색 그대로)
    el.appendChild(renderer.domElement)

    // 칸 이름표(HTML 글자)를 3D 위에 띄우는 두 번째 렌더러
    labelRenderer = new CSS2DRenderer()
    labelRenderer.domElement.className = 'labels'
    el.appendChild(labelRenderer.domElement)

    scene = new THREE.Scene()
    scene.background = PLAIN
    // 주변광: 방 안 빛이 벽에 튕겨 은은하게 퍼지는 느낌 (반사광 흉내)
    const pmrem = new THREE.PMREMGenerator(renderer)
    scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture
    scene.environmentIntensity = 0.45
    hemi = new THREE.HemisphereLight(0xfff8ef, 0xcfc4b4, 0.8)
    scene.add(hemi)

    // 해 = 그림자를 만드는 빛 하나. 위치는 applySun()이 계절·시각으로 계산
    sunLight = new THREE.DirectionalLight(0xfff1d6, 2.2)
    sunLight.castShadow = true
    sunLight.shadow.mapSize.set(2048, 2048)
    sunLight.shadow.bias = -0.0004
    sunLight.shadow.normalBias = 0.03
    Object.assign(sunLight.shadow.camera, { left: -9, right: 9, top: 9, bottom: -9, near: 0.5, far: 60 })
    scene.add(sunLight, sunLight.target)

    camera = new THREE.PerspectiveCamera(42, 1, 0.05, 200)
    controls = new OrbitControls(camera, labelRenderer.domElement)
    controls.enableDamping = true

    labelRenderer.domElement.addEventListener('pointerdown', onPointerDown)
    labelRenderer.domElement.addEventListener('pointerup', onPointerUp)

    // 후처리: 장면 그리기 → AO(벽과 바닥이 만나는 곳, 가구 밑이 은은하게 어두워짐) → 색 보정
    // 후처리를 쓰면 기본 계단 현상 제거(안티앨리어싱)가 꺼져서, 화면 버퍼에 4배 샘플링을 직접 켬
    composer = new EffectComposer(renderer, new THREE.WebGLRenderTarget(el.clientWidth, el.clientHeight, { type: THREE.HalfFloatType, samples: 4 }))
    composer.addPass(new RenderPass(scene, camera))
    const ao = new GTAOPass(scene, camera, el.clientWidth, el.clientHeight)
    ao.updateGtaoMaterial({ radius: 0.35, distanceExponent: 1.5, thickness: 1, scale: 1.1, samples: 16 })
    ao.blendIntensity = 0.85
    composer.addPass(ao)
    composer.addPass(new OutputPass())

    build()
    applySun()
    observer = new ResizeObserver(resize)
    observer.observe(el)
    resize()
    renderer.setAnimationLoop(() => {
      controls.update()
      composer.render()
      labelRenderer.render(scene, camera)
    })
  } catch (e) {
    error.value = '이 브라우저에서는 3D를 그릴 수 없어요. 평면도로 봐 주세요.'
  }
})

// 다른 매물 → 새로 짓기 / 벽 높이 → 다시 짓되 카메라는 그대로
watch(() => props.house?.id, () => scene && (build(), applySun()))
watch(lowWalls, () => scene && build(false))
watch(sun, () => scene && applySun())
watch(mode, (m) => {
  if (!scene) return
  roomLabels.forEach((l) => (l.visible = m !== 'inside'))
  if (person) person.visible = m !== 'inside'
  if (roof) roof.material = m === 'inside' ? MAT.ceiling : HIDDEN
  if (ceilingLights) ceilingLights.visible = m === 'inside'
  if (outdoors) outdoors.visible = m === 'inside'
  scene.background = m === 'inside' ? SKY : PLAIN
  if (m === 'inside') {
    lowWalls.value = false
    measuring.value = false
    viewInside()
  } else viewAngled()
})
watch(insideRoom, () => mode.value === 'inside' && viewInside())
watch(measuring, (on) => { if (!on) clearMeasure() })

onBeforeUnmount(() => {
  observer?.disconnect()
  renderer?.setAnimationLoop(null)
  clearModel()
  controls?.dispose()
  renderer?.dispose()
})

function resize() {
  const { clientWidth: w, clientHeight: h } = stage.value
  renderer.setSize(w, h)
  composer.setSize(w, h)
  labelRenderer.setSize(w, h)
  camera.aspect = w / h
  camera.updateProjectionMatrix()
}

function disposeTree(obj) {
  obj.traverse((o) => {
    o.geometry?.dispose()
    o.material?.dispose?.()
    if (o.isCSS2DObject) o.element.remove()
  })
}
function clearModel() {
  if (!model) return
  disposeTree(model)
  scene.remove(model)
  model = null
  floors = []
  roomLabels = []
  measureGroup = null
  measurePoints = []
  measured.value = null
}

// 문틀: 문 양옆·위에 4cm 나무 띠
function doorFrame(seg, s0, s1, top) {
  seg(s0 - 0.04, s0, 0, top + 0.04, MAT.door, 0.02)
  seg(s1, s1 + 0.04, 0, top + 0.04, MAT.door, 0.02)
  seg(s0 - 0.04, s1 + 0.04, top, top + 0.04, MAT.door, 0.02)
}

// 문짝: 현관문은 닫힌 철문, 방문은 90도 열어 둔 모양 (평면도의 문 열림 표시와 같은 쪽)
function doorLeaf(w, o, horizontal, t, h) {
  const g = new THREE.Group()
  const leafW = o.width - 0.02
  if (w.outer) {
    const x = horizontal ? w.x1 + o.at + 0.01 : w.x1 - 0.025
    const z = horizontal ? w.y1 - 0.025 : w.y1 + o.at + 0.01
    box(g, x, 0, z, horizontal ? leafW : 0.05, h, horizontal ? 0.05 : leafW, MAT.frontDoor, 0.01)
    // 손잡이 (집 안쪽 면)
    const hx = horizontal ? x + leafW - 0.12 : x + 0.05
    const hz = horizontal ? z + 0.05 : z + leafW - 0.15
    box(g, hx, 1.0, hz, horizontal ? 0.06 : 0.04, 0.2, horizontal ? 0.04 : 0.06, MAT.steel)
  } else if (horizontal) {
    // 가로벽: 경첩 = 구멍 왼쪽 끝, 문은 +z 쪽으로 열림
    const x = w.x1 + o.at
    const z = w.y1 + t / 2
    box(g, x, 0, z, 0.04, h, leafW, MAT.door, 0.005)
    box(g, x + 0.04, 0.95, z + leafW - 0.1, 0.03, 0.03, 0.08, MAT.steel)
    box(g, x - 0.03, 0.95, z + leafW - 0.1, 0.03, 0.03, 0.08, MAT.steel)
  } else {
    // 세로벽: 문은 -x 쪽으로 열림
    const x = w.x1 - t / 2 - leafW
    const z = w.y1 + o.at
    box(g, x, 0, z, leafW, h, 0.04, MAT.door, 0.005)
    box(g, x + 0.02, 0.95, z + 0.04, 0.08, 0.03, 0.03, MAT.steel)
    box(g, x + 0.02, 0.95, z - 0.03, 0.08, 0.03, 0.03, MAT.steel)
  }
  model.add(g)
}

// 이중창 샷시: 바깥 창틀(흰 PVC) 안에 미닫이 창 2짝이 앞뒤로 겹치고, 바깥쪽 레일 절반엔 방충망. + 커튼
function windowFrame(seg, s0, s1, w, horizontal, t, inward, y0) {
  const y1 = DOOR_H
  const f = 0.06
  const depth = 0.14 - t                            // seg의 wide: 벽 두께 t → 창틀 깊이 14cm
  seg(s0, s0 + f, y0, y1, MAT.pvc, depth)
  seg(s1 - f, s1, y0, y1, MAT.pvc, depth)
  seg(s0, s1, y0, y0 + f, MAT.pvc, depth)
  seg(s0, s1, y1 - f, y1, MAT.pvc, depth)
  // 창 한 짝: 틀 4개 + 유리. shift = 벽 두께 방향으로 얼마나 안/밖에 있는지
  const mid = (s0 + s1) / 2
  const sash = (a, b, shift) => {
    const g = 0.045
    const piece = (p, q, h0, h1, m, thick) => {
      if (horizontal) box(model, w.x1 + p, h0, w.y1 + shift - thick / 2, q - p, h1 - h0, thick, m, 0.004)
      else box(model, w.x1 + shift - thick / 2, h0, w.y1 + p, thick, h1 - h0, q - p, m, 0.004)
    }
    piece(a, a + g, y0 + f, y1 - f, MAT.pvc, 0.05)
    piece(b - g, b, y0 + f, y1 - f, MAT.pvc, 0.05)
    piece(a, b, y0 + f, y0 + f + g, MAT.pvc, 0.05)
    piece(a, b, y1 - f - g, y1 - f, MAT.pvc, 0.05)
    piece(a + g, b - g, y0 + f + g, y1 - f - g, MAT.glass, 0.006)
  }
  const ins = inward * 0.035                         // 안쪽 레일
  sash(s0 + f, mid + 0.04, ins)                      // 안쪽 창 (왼쪽, 가운데서 살짝 겹침)
  sash(mid - 0.04, s1 - f, -ins)                     // 바깥 창 (오른쪽)
  // 방충망: 바깥 레일 왼쪽 절반 (회색 망)
  if (horizontal) box(model, w.x1 + s0 + f, y0 + f, w.y1 - inward * 0.065 - 0.003, mid - s0 - f, y1 - y0 - f * 2, 0.006, MAT.screen, 0)
  else box(model, w.x1 - inward * 0.065 - 0.003, y0 + f, w.y1 + s0 + f, 0.006, y1 - y0 - f * 2, mid - s0 - f, MAT.screen, 0)
  // 창문 손잡이(크리센트)
  if (horizontal) box(model, w.x1 + mid - 0.06, y0 + (y1 - y0) / 2, w.y1 + inward * 0.065 - 0.01, 0.03, 0.08, 0.02, MAT.steel, 0.005)
  else box(model, w.x1 + inward * 0.065 - 0.01, y0 + (y1 - y0) / 2, w.y1 + mid - 0.06, 0.02, 0.08, 0.03, MAT.steel, 0.005)

  // 커튼: 창 양옆에 주름(얇은 판 여러 장을 지그재그로) + 커튼봉
  const off = inward * (t / 2 + 0.12)
  const panel = Math.min(0.45, (s1 - s0) * 0.22)
  const ctop = Math.min(WALL_H - 0.06, y1 + 0.22)
  for (const [a, b] of [[s0 - 0.15, s0 - 0.15 + panel], [s1 + 0.15 - panel, s1 + 0.15]]) {
    const n = 8
    for (let i = 0; i < n; i++) {
      const p0 = a + ((b - a) * i) / n
      const wob = (i % 2 ? 0.035 : -0.005) * inward
      if (horizontal) box(model, w.x1 + p0, 0.02, w.y1 + off + wob - 0.008, (b - a) / n + 0.012, ctop - 0.02, 0.016, MAT.curtain, 0.006)
      else box(model, w.x1 + off + wob - 0.008, 0.02, w.y1 + p0, 0.016, ctop - 0.02, (b - a) / n + 0.012, MAT.curtain, 0.006)
    }
  }
  const rodLen = s1 - s0 + 0.4
  if (horizontal) box(model, w.x1 + s0 - 0.2, ctop, w.y1 + off - 0.01, rodLen, 0.022, 0.022, MAT.brushed, 0.01)
  else box(model, w.x1 + off - 0.01, ctop, w.y1 + s0 - 0.2, 0.022, 0.022, rodLen, MAT.brushed, 0.01)
}

// 벽 한 면에 붙는 작은 것 놓기: 벽 w의 s 지점, 높이 y, 집 안쪽 방향 side(+1/-1)으로 두께 d만큼
function onWall(w, s, y, side, t, wid, h, d, material, r = 0.004) {
  const horizontal = w.y1 === w.y2
  const face = side * (t / 2)
  if (horizontal) return box(model, w.x1 + s - wid / 2, y, w.y1 + face + (side > 0 ? 0 : -d), wid, h, d, material, r)
  return box(model, w.x1 + face + (side > 0 ? 0 : -d), y, w.y1 + s - wid / 2, d, h, wid, material, r)
}

// 욕실 벽 타일: 욕실 칸의 네 벽 안쪽 면에 1cm 타일 판을 붙임 (문 구멍은 비움)
function cladBath(r, L, H) {
  for (const w of L.walls) {
    const t = w.outer ? 0.2 : 0.1
    const horizontal = w.y1 === w.y2
    let side, from, to, start
    if (horizontal && (Math.abs(w.y1 - r.y) < 0.01 || Math.abs(w.y1 - (r.y + r.d)) < 0.01)) {
      side = Math.abs(w.y1 - r.y) < 0.01 ? 1 : -1
      from = Math.max(w.x1, r.x); to = Math.min(w.x2, r.x + r.w); start = w.x1
    } else if (!horizontal && (Math.abs(w.x1 - r.x) < 0.01 || Math.abs(w.x1 - (r.x + r.w)) < 0.01)) {
      side = Math.abs(w.x1 - r.x) < 0.01 ? 1 : -1
      from = Math.max(w.y1, r.y); to = Math.min(w.y2, r.y + r.d); start = w.y1
    } else continue
    if (to - from < 0.05) continue
    // 구멍 빼고 토막내기
    let p = from - start
    const end = to - start
    const holes = w.openings.filter((o) => o.at < end && o.at + o.width > p).sort((a, b) => a.at - b.at)
    const pieces = []
    for (const o of holes) { if (o.at > p) pieces.push([p, o.at, 0, H]); pieces.push([o.at, o.at + o.width, Math.min(DOOR_H, H), H]); p = o.at + o.width }
    if (p < end) pieces.push([p, end, 0, H])
    for (const [a, b, h0, h1] of pieces) {
      if (b - a < 0.02 || h1 - h0 < 0.02) continue
      onWall(w, (a + b) / 2, h0, side, t, b - a, h1 - h0, 0.012, wallMaterial(b - a, h1 - h0, true), 0)
    }
  }
}

// ---- 집 짓기 ----
function build(resetCamera = true) {
  clearModel()
  model = new THREE.Group()
  const L = layout.value
  const H = lowWalls.value ? 1.0 : WALL_H

  // 1) 바닥: 방·거실은 강마루, 욕실·주방은 타일, 현관은 포세린 타일이고 한 단(10cm) 낮음
  for (const r of L.rooms) {
    const top = r.type === 'hall' ? -STEP : 0
    const m = new THREE.Mesh(new THREE.BoxGeometry(r.w, top + 0.2, r.d), floorMaterial(r.type, r.w, r.d))
    m.position.set(r.x + r.w / 2, (top - 0.2) / 2, r.y + r.d / 2)
    m.receiveShadow = true
    model.add(m)
    floors.push(m)
    if (r.type === 'hall') flat(model, r.x, -0.03, r.y + r.d - 0.03, r.w, 0.03, 0.06, MAT.marble)   // 현관 단 끝 대리석 (마루귀틀)
  }

  // 2) 벽: 구멍(문·창문)을 뺀 토막마다 상자 하나 + 걸레받이 + 문틀·문짝 + 샷시
  for (const w of L.walls) {
    const t = w.outer ? 0.2 : 0.1                      // 벽 두께
    const horizontal = w.y1 === w.y2
    const len = horizontal ? w.x2 - w.x1 : w.y2 - w.y1
    // 벽 위 s~e 구간을 높이 y0~y1로 채우기 (wide = 두께에 더할 값)
    const seg = (s, e, y0, y1, material, wide = 0) => {
      if (e - s < 0.01 || y1 - y0 < 0.01) return
      const m = material ?? wallMaterial(e - s, y1 - y0)
      if (horizontal) flat(model, w.x1 + s, y0, w.y1 - (t + wide) / 2, e - s, y1 - y0, t + wide, m)
      else flat(model, w.x1 - (t + wide) / 2, y0, w.y1 + s, t + wide, y1 - y0, e - s, m)
    }
    const baseboard = (s, e) => seg(s, e, 0, 0.07, MAT.baseboard, 0.024)   // 바닥과 벽 사이 7cm 걸레받이
    const inward = horizontal ? (w.y1 < 0.01 ? 1 : -1) : (w.x1 < 0.01 ? 1 : -1)   // 바깥벽의 집 안쪽 방향

    let pos = 0
    for (const o of [...w.openings].sort((a, b) => a.at - b.at)) {
      seg(pos, o.at, -0.2, H)
      baseboard(pos, o.at)
      const s0 = o.at
      const s1 = o.at + o.width
      const top = Math.min(DOOR_H, H)
      if (o.kind === 'door') {
        seg(s0, s1, top, H)                                            // 문 위 벽
        doorFrame(seg, s0, s1, top)
        doorLeaf(w, o, horizontal, t, top - 0.04)
        if (!w.outer) seg(s0, s1, -0.2, 0.012, MAT.marble, 0.01)       // 문턱 대리석
      } else if (o.kind === 'open') {
        seg(s0, s1, top, H)                                            // 트인 곳: 위만 막힘
      } else {
        const sill = Math.min(o.sill ?? 0.9, H)
        seg(s0, s1, -0.2, sill)                                        // 창문 아래 벽
        seg(s0, s1, top, H)                                            // 창문 위
        seg(s0 - 0.02, s1 + 0.02, sill - 0.025, sill, MAT.stone, 0.06) // 창턱 대리석
        if (H > sill) windowFrame(seg, s0, s1, w, horizontal, t, inward, sill)
      }
      pos = s1
    }
    seg(pos, len, -0.2, H)
    baseboard(pos, len)

    // 벽에 붙은 것: 현관 옆 월패드, 방문 옆 스위치 (문이 열리는 쪽 벽면)
    if (H >= 1.5) {
      for (const o of w.openings) {
        if (o.kind !== 'door') continue
        if (w.outer) {
          const at = o.at > 0.4 ? o.at - 0.25 : o.at + o.width + 0.25
          onWall(w, at, 1.35, inward, t, 0.2, 0.26, 0.02, MAT.plastic, 0.006)
          onWall(w, at, 1.38, inward, t + 0.006, 0.15, 0.19, 0.02, MAT.wallpadScreen, 0.004)
        } else {
          const side = horizontal ? 1 : -1                             // 문이 열리는 쪽 (평면도와 같음)
          const at = o.at + o.width + 0.12
          if (at < len - 0.05) onWall(w, at, 1.1, side, t, 0.08, 0.12, 0.012, MAT.plastic, 0.004)
        }
      }
    }
  }

  // 욕실 벽은 타일
  for (const r of L.rooms) if (r.type === 'bath') cladBath(r, L, H)

  // 3) 천장: 밖에서 볼 땐 안 보이지만 그림자는 만듦(햇빛이 창으로만 들어옴), 방 안에서 볼 땐 흰 천장 + LED 평판등
  if (!lowWalls.value) {
    roof = flat(model, -0.2, WALL_H, -0.2, L.wDraw + 0.4, 0.05, L.dDraw + 0.4, mode.value === 'inside' ? MAT.ceiling : HIDDEN)
    roof.receiveShadow = true
    ceilingLights = new THREE.Group()
    for (const r of L.rooms) {
      if (!r.name || r.w < 1.2) continue
      const size = r.type === 'bath' ? 0.3 : r.area > 12 ? 0.6 : 0.5
      flat(ceilingLights, r.x + r.w / 2 - size / 2, WALL_H - 0.012, r.y + r.d / 2 - size / 2, size, 0.012, size, MAT.ledPanel)
    }
    ceilingLights.traverse((o) => (o.castShadow = false))
    ceilingLights.visible = mode.value === 'inside'
    model.add(ceilingLights)
  }

  // 창밖: 하늘은 배경, 4~12m 앞에 옆 건물 (방 안에서 볼 때만). 햇빛 계산엔 영향 없음
  outdoors = new THREE.Group()
  const far = props.house?.housingType === 'OFFICETEL' ? 14 : 5
  const nb = flat(outdoors, -6, -3, L.dDraw + far, L.wDraw + 12, props.house?.housingType === 'OFFICETEL' ? 30 : 9, 6, MAT.neighbor)
  nb.castShadow = false
  for (let i = 0; i < Math.ceil((L.wDraw + 12) / 2.2); i++) {             // 옆 건물 창문들
    for (let j = 0; j < (props.house?.housingType === 'OFFICETEL' ? 10 : 3); j++) {
      const win = flat(outdoors, -5.4 + i * 2.2, 0.6 + j * 2.8, L.dDraw + far - 0.02, 1.4, 1.3, 0.02, MAT.neighborWin)
      win.castShadow = false
    }
  }
  outdoors.visible = mode.value === 'inside'
  model.add(outdoors)

  // 4) 가구 (모양은 roomModels.js)
  for (const f of L.furniture) furniture(model, f, L.wDraw, L.dDraw)

  // 5) 크기 감 잡기용 사람 (키 170cm)
  const hall = L.rooms.find((r) => r.type === 'living') ?? L.rooms.find((r) => r.type === 'room' && r.name) ?? L.rooms[0]
  person = new THREE.Group()
  person.visible = mode.value !== 'inside'
  const mat = new THREE.MeshStandardMaterial({ color: 0x3c5a73 })
  const body = new THREE.Mesh(new THREE.CapsuleGeometry(0.17, 1.05, 6, 16), mat)
  body.position.y = 0.17 + 0.525 + 0.02
  const head = new THREE.Mesh(new THREE.SphereGeometry(0.13, 16, 12), mat)
  head.position.y = 1.58
  person.add(body, head)
  person.traverse((o) => (o.castShadow = true))
  person.position.set(hall.x + hall.w / 2, 0, hall.y + Math.min(hall.d / 2, 0.7))
  model.add(person)

  // 6) 칸 이름표: "방 1 / 9.4㎡ · 2.8평"
  for (const r of L.rooms) {
    if (!r.name || r.w < 1.2) continue
    const div = document.createElement('div')
    div.className = 'room-label'
    div.innerHTML = '<b></b><span></span>'
    div.querySelector('b').textContent = r.name
    div.querySelector('span').textContent = `${r.area}㎡ · ${(r.area / PYEONG).toFixed(1)}평`
    const label = new CSS2DObject(div)
    label.visible = mode.value !== 'inside'
    roomLabels.push(label)
    label.position.set(r.x + r.w / 2, H + 0.15, r.y + r.d / 2)
    model.add(label)
  }

  measureGroup = new THREE.Group()
  model.add(measureGroup)

  // 집 가운데를 (0,0)에 맞추기
  model.position.set(-L.wDraw / 2, 0, -L.dDraw / 2)
  scene.add(model)

  scene.background = mode.value === 'inside' ? SKY : PLAIN
  if (resetCamera) mode.value === 'inside' ? viewInside() : viewAngled()
}

// ---- 햇빛: 계절·시각 → 해 위치 → 빛 방향 ----
// 창문은 늘 뒷벽(+z 쪽)에 있음. 그 방향을 사용자가 고른 방위(예: 남향)로 보고 해를 돌려 놓음
function applySun() {
  const s = sunNow.value
  const r = THREE.MathUtils.degToRad(relativeAngle(s.bearing, FACINGS[sun.facing].bearing))
  const alt = THREE.MathUtils.degToRad(Math.max(s.altitude, 0))
  const dist = 25
  sunLight.position.set(-Math.sin(r) * Math.cos(alt) * dist, Math.sin(alt) * dist, Math.cos(r) * Math.cos(alt) * dist)
  const up = s.altitude > 0
  sunLight.intensity = up ? 2.4 * Math.min(1, s.altitude / 15 + 0.2) : 0
  // 해가 낮으면 빛이 노랗게, 지면 실내가 어두워짐
  sunLight.color.setHSL(0.1, up ? 0.9 - Math.min(s.altitude, 40) / 60 : 0, 0.75)
  hemi.intensity = up ? 0.8 : 0.35
  scene.environmentIntensity = up ? 0.45 : 0.2
}

// ---- 카메라 ----
let lastSize = 6
function viewAngled() {
  const L = layout.value
  lastSize = Math.max(L.wDraw, L.dDraw)
  Object.assign(controls, { minDistance: 1, maxDistance: 40, enableZoom: true, enablePan: true, rotateSpeed: 1, maxPolarAngle: Math.PI * 0.47 })
  camera.fov = 42
  camera.updateProjectionMatrix()
  camera.position.set(lastSize * 0.5, lastSize * 2.0, lastSize * 0.95)
  controls.target.set(0, 0.6, 0)
  controls.update()
}
function viewTop() {
  mode.value = 'outside'
  camera.position.set(0, lastSize * 1.9, 0.01)
  controls.target.set(0, 0, 0)
  controls.update()
}
// 방 안 눈높이 1.6m에 서서, 문 쪽 구석에서 창문 쪽 대각선을 바라봄. 끌면 고개 돌리듯 둘러봄
function viewInside() {
  const L = layout.value
  const r = L.rooms[insideRoom.value] ?? L.rooms[0]
  const ox = -L.wDraw / 2
  const oz = -L.dDraw / 2
  // 서 있을 자리: 가구·열린 문짝과 안 겹치는 첫 후보 (방 앞쪽 가운데 → 왼쪽 → 오른쪽 → 한가운데)
  const blocked = (px, pz) =>
    L.furniture.some((f) => px > f.x - 0.25 && px < f.x + f.w + 0.25 && pz > f.y - 0.25 && pz < f.y + f.d + 0.25) ||
    L.walls.some((w) => w.y1 === w.y2 && !w.outer && w.openings.some((o) =>
      o.kind === 'door' && Math.abs(px - (w.x1 + o.at)) < 0.25 && pz > w.y1 && pz < w.y1 + o.width + 0.2))
  const fy = Math.min(0.7, r.d * 0.25)
  const spots = [[0.5, fy], [0.25, fy], [0.75, fy], [0.5, r.d * 0.5], [0.3, r.d * 0.5], [0.7, r.d * 0.5]]
    .map(([a, b]) => [r.x + r.w * a, r.y + b])
  const [ex, ez] = spots.find(([a, b]) => !blocked(a, b)) ?? spots[0]
  const eye = new THREE.Vector3(ox + ex, 1.6, oz + ez)
  // 바라볼 곳: 이 칸 가구들의 한가운데 (가구 없으면 칸 안쪽 끝)
  const inRoom = L.furniture.filter((f) => f.x + f.w / 2 > r.x && f.x + f.w / 2 < r.x + r.w && f.y + f.d / 2 > r.y && f.y + f.d / 2 < r.y + r.d)
  const [lx, lz] = inRoom.length
    ? [inRoom.reduce((a, f) => a + f.x + f.w / 2, 0) / inRoom.length, inRoom.reduce((a, f) => a + f.y + f.d / 2, 0) / inRoom.length]
    : [r.x + r.w / 2, r.y + r.d]
  const look = new THREE.Vector3(ox + lx, 1.0, oz + lz)
  const dir = look.sub(eye).normalize().multiplyScalar(0.1)
  Object.assign(controls, { minDistance: 0.01, maxDistance: 0.2, enableZoom: false, enablePan: false, rotateSpeed: -0.4, maxPolarAngle: Math.PI * 0.85 })
  camera.fov = 75                                   // 사람 눈처럼 넓게
  camera.updateProjectionMatrix()
  camera.position.copy(eye)
  controls.target.copy(eye.clone().add(dir))
  controls.update()
}
function enterRoom(i) {
  insideRoom.value = i
  mode.value = 'inside'
  viewInside()
}

// ---- 길이 재기: 바닥을 두 번 찍으면 거리. 세 번째 찍으면 새로 시작 ----
let downAt = null
function onPointerDown(e) { downAt = [e.clientX, e.clientY] }
function onPointerUp(e) {
  if (!measuring.value || !downAt) return
  if (Math.hypot(e.clientX - downAt[0], e.clientY - downAt[1]) > 5) return   // 끌어서 돌린 건 클릭 아님
  const rect = labelRenderer.domElement.getBoundingClientRect()
  const ndc = new THREE.Vector2(((e.clientX - rect.left) / rect.width) * 2 - 1, -((e.clientY - rect.top) / rect.height) * 2 + 1)
  const ray = new THREE.Raycaster()
  ray.setFromCamera(ndc, camera)
  const hit = ray.intersectObjects(floors)[0]
  if (!hit) return
  if (measurePoints.length === 2) clearMeasure()
  const p = model.worldToLocal(hit.point.clone())
  p.y = 0.03
  measurePoints.push(p)
  const dot = new THREE.Mesh(new THREE.SphereGeometry(0.06, 12, 8), new THREE.MeshBasicMaterial({ color: 0xe0452b }))
  dot.position.copy(p)
  measureGroup.add(dot)
  if (measurePoints.length === 2) {
    const [a, b] = measurePoints
    const line = new THREE.Line(new THREE.BufferGeometry().setFromPoints([a, b]), new THREE.LineBasicMaterial({ color: 0xe0452b }))
    measureGroup.add(line)
    measured.value = Math.round(a.distanceTo(b) * 100) / 100
    const div = document.createElement('div')
    div.className = 'measure-label'
    div.textContent = `${measured.value}m`
    const label = new CSS2DObject(div)
    label.position.copy(a.clone().add(b).multiplyScalar(0.5))
    measureGroup.add(label)
  }
}
function clearMeasure() {
  if (!measureGroup) return
  disposeTree(measureGroup)
  measureGroup.clear()
  measurePoints = []
  measured.value = null
}
</script>

<template>
  <div class="room3d">
    <div ref="stage" class="stage" :class="{ measuring }"></div>
    <p v-if="error" class="error">{{ error }}</p>

    <template v-else>
      <!-- 화면 위 버튼: 보는 방법 -->
      <div class="tools">
        <button class="btn" :class="{ on: mode === 'outside' }" @click="mode === 'outside' ? viewAngled() : (mode = 'outside')">비스듬히</button>
        <button class="btn" @click="viewTop">위에서</button>
        <select :value="mode === 'inside' ? insideRoom : ''" @change="enterRoom(Number($event.target.value))">
          <option value="" disabled>방 안에서 보기</option>
          <option v-for="r in rooms" :key="r.i" :value="r.i">{{ r.name }} 안에서</option>
        </select>
        <label v-if="mode === 'outside'" class="check"><input v-model="lowWalls" type="checkbox" /> 벽 낮추기</label>
        <label v-if="mode === 'outside'" class="check"><input v-model="measuring" type="checkbox" /> 길이 재기</label>
        <span class="howto">끌어서 돌리기 · 휠로 확대 · 파란 사람 = 키 170cm</span>
      </div>
      <p v-if="measuring" class="measure-tip">
        {{ measured != null ? `${measured}m예요. 다시 찍으면 새로 재요.` : '바닥을 두 번 찍어 보세요.' }}
      </p>

      <!-- 화면 아래: 햇빛 -->
      <div class="sun">
        <div class="row">
          <b>햇빛</b>
          <select v-model="sun.facing" title="창이 어느 쪽인지">
            <option v-for="(f, k) in FACINGS" :key="k" :value="k">창이 {{ f.name }}</option>
          </select>
          <select v-model="sun.season">
            <option v-for="(s, k) in SEASONS" :key="k" :value="k">{{ s.name }}</option>
          </select>
          <input v-model.number="sun.hour" type="range" min="6" max="20" step="0.25" class="grow" />
          <span class="time">{{ hourText }}</span>
        </div>
        <p class="muted">
          <template v-if="sunNow.altitude <= 0">이 시각엔 해가 없어요. </template>
          {{ FACINGS[sun.facing].name }} 창이면 {{ SEASONS[sun.season].name.split(' ')[0] }}에 해가 직접 드는 시간은
          <b>약 {{ sunHours.hours }}시간</b><template v-if="sunHours.range"> ({{ sunHours.range }})</template>이에요.
        </p>
      </div>
          </template>
  </div>
</template>

<style scoped>
.room3d { position: relative; }
.stage { position: relative; width: 100%; height: 440px; border-radius: 8px; overflow: hidden; touch-action: none; }
.stage.measuring { cursor: crosshair; }
.stage :deep(.labels) { position: absolute; top: 0; left: 0; }
.stage :deep(.room-label) {
  background: rgba(255, 253, 249, 0.9); border: 1px solid var(--border); border-radius: 6px;
  padding: 2px 7px; font-size: 12px; text-align: center; line-height: 1.3; pointer-events: none;
}
.stage :deep(.room-label b) { display: block; font-size: 13px; }
.stage :deep(.room-label span) { color: var(--sub); }
.stage :deep(.measure-label) { background: #e0452b; color: #fff; font-weight: 700; font-size: 13px; padding: 2px 8px; border-radius: 99px; pointer-events: none; }
.tools { position: absolute; top: 10px; left: 10px; right: 10px; display: flex; gap: 6px; align-items: center; flex-wrap: wrap; }
.tools .btn, .tools select, .check { padding: 6px 12px; font-size: 13px; background-color: rgba(255, 253, 249, 0.96); border: 1px solid var(--border); border-radius: 8px; }
.tools select { padding-right: 30px; }
.howto { margin-left: auto; font-size: 12px; color: var(--sub); background: rgba(255, 253, 249, 0.85); padding: 4px 8px; border-radius: 6px; }
.tools .btn.on { background: var(--accent-soft); border-color: var(--accent); color: var(--accent); font-weight: 700; }
.check { display: flex; gap: 4px; align-items: center; }
.measure-tip { position: absolute; top: 50px; left: 10px; margin: 0; background: rgba(255, 253, 249, 0.94); padding: 4px 10px; border-radius: 8px; font-size: 13px; }
.sun { margin-top: 10px; }
.sun .row { gap: 10px; }
.sun .grow { flex: 1; min-width: 140px; }
.sun .time { min-width: 86px; font-variant-numeric: tabular-nums; }
.sun p { margin: 6px 0 0; }
.hint { margin: 4px 0 0; font-size: 12px; }
</style>
