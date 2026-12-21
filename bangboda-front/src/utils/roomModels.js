// 3D 방을 "실제 집처럼" 보이게 하는 재료(질감)와 가구·설비 모양 모음 — Room3D.vue가 씀
//
// 게임처럼 보이는 이유 → 고친 방법
// 1) 색이 쨍하고 평평함     → 실제 원룸 마감 색(흰 실크벽지, 밝은 강마루, 하이그로시 주방)으로 채도를 낮추고,
//                            질감마다 "요철 지도(normal map)"를 만들어 빛을 받으면 판자 틈·타일 줄눈·벽지 결이 보이게
// 2) 모서리가 칼같이 날카로움 → 가구 모서리를 1~2cm 둥글게 (RoundedBoxGeometry)
// 3) 생활 디테일이 없음     → 한국 원룸·오피스텔에 실제로 있는 것: 현관 단차·신발장 거울, 월패드, 스위치·콘센트,
//                            벽걸이 에어컨, 레인지후드·전자레인지·드럼세탁기, 욕실 벽 타일, 이중창 샷시·방충망
//
// 질감은 사진 파일 없이 <canvas>에 직접 그림 → 이미지 파일을 따로 안 넣어도 되고 저작권 걱정도 없음
// 좌표: (x, z) = 바닥에서 왼쪽 앞 모서리, y = 높이. 단위 m
import * as THREE from 'three'
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js'

// ---------- 질감 (canvas) ----------
// draw(g, s, hg): g에 색을, hg에 높낮이(흰색 = 높음, 검정 = 낮음)를 그림 → 높낮이로 요철 지도를 만듦
function makeCanvas(size) {
  const c = document.createElement('canvas')
  c.width = c.height = size
  return c
}
function toTexture(canvas, color = true) {
  const t = new THREE.CanvasTexture(canvas)
  t.wrapS = t.wrapT = THREE.RepeatWrapping
  if (color) t.colorSpace = THREE.SRGBColorSpace
  t.anisotropy = 8
  return t
}
// 높낮이 그림 → 요철 지도: 옆 픽셀과 높이 차이로 면이 기운 방향을 계산
function heightToNormal(hc, strength = 2) {
  const s = hc.width
  const src = hc.getContext('2d').getImageData(0, 0, s, s).data
  const out = makeCanvas(s)
  const og = out.getContext('2d')
  const img = og.createImageData(s, s)
  const h = (x, y) => src[(((y + s) % s) * s + ((x + s) % s)) * 4] / 255
  for (let y = 0; y < s; y++) {
    for (let x = 0; x < s; x++) {
      const dx = (h(x + 1, y) - h(x - 1, y)) * strength
      const dy = (h(x, y + 1) - h(x, y - 1)) * strength
      const len = Math.hypot(dx, dy, 1)
      const i = (y * s + x) * 4
      img.data[i] = ((-dx / len) * 0.5 + 0.5) * 255
      img.data[i + 1] = ((dy / len) * 0.5 + 0.5) * 255
      img.data[i + 2] = ((1 / len) * 0.5 + 0.5) * 255
      img.data[i + 3] = 255
    }
  }
  og.putImageData(img, 0, 0)
  return toTexture(out, false)
}
function surface(size, draw, strength) {
  const c = makeCanvas(size)
  const hc = makeCanvas(size)
  const hg = hc.getContext('2d')
  hg.fillStyle = '#fff'
  hg.fillRect(0, 0, size, size)
  draw(c.getContext('2d'), size, hg)
  return { map: toTexture(c), normalMap: heightToNormal(hc, strength) }
}

// 강마루: 폭 같은 판자(보통 폭 약 20cm), 길이 엇갈림, 결 무늬, 판자 틈은 살짝 파임. 한 장 = 1.2m
function woodSurface(hsl) {
  return surface(1024, (g, s, hg) => {
    const rows = 6
    const h = s / rows
    for (let r = 0; r < rows; r++) {
      let x = -Math.random() * s * 0.7
      while (x < s) {
        const len = s * (0.55 + Math.random() * 0.45)
        const l = hsl[2] + (Math.random() - 0.5) * 5
        g.fillStyle = `hsl(${hsl[0] + (Math.random() - 0.5) * 3}, ${hsl[1]}%, ${l}%)`
        g.fillRect(x, r * h, len, h)
        for (let k = 0; k < 16; k++) {
          const y = r * h + Math.random() * h
          g.strokeStyle = `hsla(${hsl[0] - 6}, ${hsl[1] + 10}%, ${l - 14}%, ${0.05 + Math.random() * 0.08})`
          g.lineWidth = 0.6 + Math.random() * 1.4
          g.beginPath()
          g.moveTo(x, y)
          g.bezierCurveTo(x + len * 0.3, y + (Math.random() - 0.5) * 10, x + len * 0.7, y + (Math.random() - 0.5) * 10, x + len, y)
          g.stroke()
        }
        if (Math.random() < 0.25) {                       // 옹이 가끔
          g.fillStyle = `hsla(${hsl[0] - 8}, ${hsl[1] + 10}%, ${l - 20}%, 0.25)`
          g.beginPath()
          g.ellipse(x + Math.random() * len, r * h + h / 2, 10, 4, 0, 0, Math.PI * 2)
          g.fill()
        }
        g.fillStyle = 'rgba(70, 50, 30, 0.35)'
        g.fillRect(x, r * h, 2, h)
        hg.fillStyle = '#000'
        hg.fillRect(x, r * h, 2, h)
        x += len
      }
      g.fillStyle = 'rgba(70, 50, 30, 0.3)'
      g.fillRect(0, r * h, s, 2)
      hg.fillStyle = '#000'
      hg.fillRect(0, r * h, s, 2)
    }
  }, 3)
}

// 타일: 줄눈은 파이고 면엔 옅은 돌 얼룩. 한 장(1.2m 또는 0.6×1.2m) 안에 nx × ny 개
function tileSurface(hsl, grout, nx, ny, size = 512) {
  return surface(size, (g, s, hg) => {
    g.fillStyle = grout
    g.fillRect(0, 0, s, s)
    hg.fillStyle = '#000'
    hg.fillRect(0, 0, s, s)
    const w = s / nx
    const h = s / ny
    const gap = Math.max(2, s / 170)
    for (let i = 0; i < nx; i++) {
      for (let j = 0; j < ny; j++) {
        const l = hsl[2] + (Math.random() - 0.5) * 2.5
        g.fillStyle = `hsl(${hsl[0]}, ${hsl[1]}%, ${l}%)`
        g.fillRect(i * w + gap, j * h + gap, w - gap * 2, h - gap * 2)
        for (let k = 0; k < 30; k++) {
          g.fillStyle = `hsla(${hsl[0]}, ${hsl[1]}%, ${l - 6 + Math.random() * 12}%, 0.12)`
          g.beginPath()
          g.arc(i * w + Math.random() * w, j * h + Math.random() * h, 2 + Math.random() * 10, 0, Math.PI * 2)
          g.fill()
        }
        hg.fillStyle = '#fff'
        hg.fillRect(i * w + gap, j * h + gap, w - gap * 2, h - gap * 2)
      }
    }
  }, 4)
}

// 실크벽지: 아주 옅은 오돌토돌 결
function wallpaperSurface() {
  return surface(512, (g, s, hg) => {
    g.fillStyle = '#f2f0eb'
    g.fillRect(0, 0, s, s)
    hg.fillStyle = '#808080'
    hg.fillRect(0, 0, s, s)
    for (let i = 0; i < 9000; i++) {
      const x = Math.random() * s
      const y = Math.random() * s
      const v = Math.random() < 0.5
      g.fillStyle = `rgba(${v ? '255,255,255' : '190,182,165'}, 0.06)`
      g.fillRect(x, y, 2, 2)
      hg.fillStyle = `rgba(${v ? '255,255,255' : '0,0,0'}, 0.35)`
      hg.fillRect(x, y, 2, 2)
    }
  }, 0.6)
}

let cache
function surfaces() {
  cache ??= {
    wood: woodSurface([33, 28, 70]),                            // 밝은 내추럴 오크 강마루 (원룸에 가장 흔한 색)
    woodLiving: woodSurface([30, 24, 64]),
    porcelain: tileSurface([30, 4, 40], '#3a3a3a', 2, 2),       // 현관: 진회색 포세린 600각
    bathFloor: tileSurface([40, 6, 78], '#9d9a94', 4, 4),       // 욕실 바닥: 300각 논슬립
    bathWall: tileSurface([45, 8, 93], '#d8d6d0', 2, 2),        // 욕실 벽: 300×600 흰 유광 (repeat로 세로 길게)
    kitchenFloor: tileSurface([35, 10, 82], '#b5b0a6', 3, 3),
    wallpaper: wallpaperSurface(),
  }
  return cache
}
function repeated(surf, rx, ry) {
  const map = surf.map.clone()
  const normalMap = surf.normalMap.clone()
  for (const t of [map, normalMap]) { t.repeat.set(rx, ry); t.needsUpdate = true }
  return { map, normalMap }
}

// 바닥 재료 (칸 크기만큼 무늬 반복 → 실제 크기)
export function floorMaterial(type, w, d) {
  const S = surfaces()
  const pick = { bath: S.bathFloor, hall: S.porcelain, kitchen: S.kitchenFloor, living: S.woodLiving }[type] ?? S.wood
  const isWood = pick === S.wood || pick === S.woodLiving
  return new THREE.MeshStandardMaterial({
    ...repeated(pick, w / 1.2, d / 1.2),
    roughness: isWood ? 0.42 : type === 'bath' ? 0.5 : 0.28,
    normalScale: new THREE.Vector2(0.6, 0.6),
  })
}
// 벽 재료: 보통은 실크벽지, 욕실은 300×600 타일 (가로 0.6m에 2장, 세로 1.2m에 2장)
export function wallMaterial(len, h, bath = false) {
  const S = surfaces()
  if (bath) return new THREE.MeshStandardMaterial({ ...repeated(S.bathWall, len / 0.6, h / 1.2), roughness: 0.12, normalScale: new THREE.Vector2(0.5, 0.5) })
  return new THREE.MeshStandardMaterial({ ...repeated(S.wallpaper, len, h), roughness: 0.85, normalScale: new THREE.Vector2(0.4, 0.4) })
}

// ---------- 재료 (실제 마감 색·광택) ----------
const M = {}
const mat = (key, opts) => (M[key] ??= new THREE.MeshStandardMaterial(opts))
export const MAT = {
  get white() { return mat('white', { color: 0xf3f2ee, roughness: 0.55 }) },
  get gloss() { return mat('gloss', { color: 0xf5f5f3, roughness: 0.08 }) },          // 하이그로시 주방 문
  get ceramic() { return mat('ceramic', { color: 0xfbfbfa, roughness: 0.1 }) },
  get oak() { return mat('oak', { color: 0xc4a582, roughness: 0.6 }) },
  get walnut() { return mat('walnut', { color: 0x76563e, roughness: 0.6 }) },
  get greyFabric() { return mat('greyFabric', { color: 0x9c9a95, roughness: 0.98 }) },
  get sofa() { return mat('sofa', { color: 0xb4aa9a, roughness: 0.98 }) },
  get linen() { return mat('linen', { color: 0xf0ede6, roughness: 0.95 }) },
  get duvet() { return mat('duvet', { color: 0xe3ddd2, roughness: 0.98 }) },
  get steel() { return mat('steel', { color: 0xbfc2c4, roughness: 0.28, metalness: 0.9 }) },
  get brushed() { return mat('brushed', { color: 0xa9adb0, roughness: 0.4, metalness: 0.85 }) },
  get black() { return mat('black', { color: 0x222224, roughness: 0.35, metalness: 0.1 }) },
  get seam() { return mat('seam', { color: 0xa9a8a4, roughness: 0.6 }) },                // 문짝 사이 틈
  get glassBlack() { return mat('glassBlack', { color: 0x111113, roughness: 0.05, metalness: 0.3 }) },
  get stone() { return mat('stone', { color: 0xdedbd5, roughness: 0.25 }) },             // 인조대리석 상판·창턱
  get marble() { return mat('marble', { color: 0xe9e7e3, roughness: 0.2 }) },
  get door() { return mat('door', { color: 0xf0ede7, roughness: 0.45 }) },             // ABS 방문 (흰색이 가장 흔함)
  get frontDoor() { return mat('frontDoor', { color: 0x4d4b49, roughness: 0.5, metalness: 0.4 }) },
  get pvc() { return mat('pvc', { color: 0xf4f4f2, roughness: 0.35 }) },
  get glass() { return mat('glass', { color: 0xdfeef5, roughness: 0.02, transparent: true, opacity: 0.12, depthWrite: false }) },
  get screen() { return mat('screen', { color: 0x55585b, roughness: 0.9, transparent: true, opacity: 0.3, depthWrite: false }) }, // 방충망
  get mirror() { return mat('mirror', { color: 0xe8eef0, roughness: 0.0, metalness: 1 }) },
  get curtain() { return mat('curtain', { color: 0xe7e2d8, roughness: 1, side: THREE.DoubleSide }) },
  get rug() { return mat('rug', { color: 0xd8d0c2, roughness: 1 }) },
  get leaf() { return mat('leaf', { color: 0x5b7451, roughness: 0.75, side: THREE.DoubleSide }) },
  get pot() { return mat('pot', { color: 0xe8e4dc, roughness: 0.7 }) },
  get baseboard() { return mat('baseboard', { color: 0xeae8e3, roughness: 0.4 }) },
  get plastic() { return mat('plastic', { color: 0xfafafa, roughness: 0.3 }) },         // 스위치·에어컨
  get ceiling() { return mat('ceiling', { color: 0xf6f5f2, roughness: 0.95 }) },
  get ledPanel() { return mat('ledPanel', { color: 0xffffff, emissive: 0xfff4e6, emissiveIntensity: 1.4, roughness: 1 }) },
  get wallpadScreen() { return mat('wallpadScreen', { color: 0x1b2430, emissive: 0x2a3d52, emissiveIntensity: 0.7, roughness: 0.1 }) },
  get neighbor() { return mat('neighbor', { color: 0xd3c8b8, roughness: 0.95, emissive: 0x6b645a, emissiveIntensity: 0.6 }) },
  get neighborWin() { return mat('neighborWin', { color: 0x3b4650, roughness: 0.1, metalness: 0.4, emissive: 0x27313a, emissiveIntensity: 0.5 }) },     // 창밖 옆 건물 (빌라 외벽 벽돌톤)
}

// ---------- 모양 도우미 ----------
// 상자: (x, z) 왼쪽 앞 모서리, y 바닥 높이, w × h × d. r = 모서리 둥글기(기본 1cm)
export function box(group, x, y, z, w, h, d, material, r = 0.01) {
  const rr = Math.min(r, w / 2 - 0.0005, h / 2 - 0.0005, d / 2 - 0.0005)
  const geo = rr > 0.002 ? new RoundedBoxGeometry(w, h, d, 2, rr) : new THREE.BoxGeometry(w, h, d)
  const mesh = new THREE.Mesh(geo, material)
  mesh.position.set(x + w / 2, y + h / 2, z + d / 2)
  mesh.castShadow = !material.transparent
  mesh.receiveShadow = true
  group.add(mesh)
  return mesh
}
export const flat = (group, x, y, z, w, h, d, material) => box(group, x, y, z, w, h, d, material, 0)
function cyl(group, cx, y, cz, rTop, rBottom, h, material, seg = 32) {
  const mesh = new THREE.Mesh(new THREE.CylinderGeometry(rTop, rBottom, h, seg), material)
  mesh.position.set(cx, y + h / 2, cz)
  mesh.castShadow = true
  mesh.receiveShadow = true
  group.add(mesh)
  return mesh
}
// 가구가 붙은 벽 쪽: 길쭉한 방향과 수직인 두 면 중 집 바깥벽에 가까운 쪽
function wallSide(f, W, D) {
  const gaps = { '-x': f.x, '+x': W - f.x - f.w, '-z': f.y, '+z': D - f.y - f.d }
  // 거의 정사각형(세탁기·냉장고)이면 네 벽 중 가장 가까운 벽
  const keys = Math.abs(f.w - f.d) < 0.06 ? ['-x', '+x', '-z', '+z'] : f.w < f.d ? ['-x', '+x'] : ['-z', '+z']
  return keys.reduce((best, k) => (gaps[k] < gaps[best] ? k : best))
}

// ---------- 가구 ----------
// f = { type, x, y(=z), w, d, h }, W·D = 집 가로·깊이
export function furniture(group, f, W, D) {
  const { x, y: z, w, d } = f
  const g = new THREE.Group()
  switch (f.type) {
    case 'bed': {
      // 패브릭 헤드보드 + 원목 프레임 + 두툼한 매트리스 + 늘어진 이불 + 베개 + 협탁·스탠드
      box(g, x, 0.06, z, w, 0.22, d, MAT.oak, 0.015)
      box(g, x + 0.05, 0, z + 0.05, w - 0.1, 0.06, d - 0.1, MAT.black, 0.005)
      box(g, x + 0.02, 0.28, z + 0.02, w - 0.04, 0.24, d - 0.08, MAT.linen, 0.06)
      box(g, x - 0.03, 0.06, z + d - 0.08, w + 0.06, 0.95, 0.08, MAT.greyFabric, 0.035)
      box(g, x - 0.01, 0.47, z + 0.01, w + 0.02, 0.09, d * 0.7, MAT.duvet, 0.04)
      box(g, x - 0.01, 0.22, z, w + 0.02, 0.3, 0.035, MAT.duvet, 0.015)
      box(g, x - 0.025, 0.25, z + 0.02, 0.03, 0.27, d * 0.68, MAT.duvet, 0.012)
      box(g, x + w - 0.005, 0.25, z + 0.02, 0.03, 0.27, d * 0.68, MAT.duvet, 0.012)
      box(g, x, 0.53, z + d * 0.7 - 0.12, w, 0.06, 0.2, MAT.duvet, 0.03)
      const n = w > 1.3 ? 2 : 1
      for (let i = 0; i < n; i++) {
        const pw = (w - 0.16) / n - 0.04
        const p = box(g, x + 0.08 + i * (pw + 0.08), 0.53, z + d - 0.58, pw, 0.14, 0.42, MAT.linen, 0.065)
        p.rotation.x = -0.12
      }
      const left = x > 0.6
      if (left || W - x - w > 0.6) {
        const nx = left ? x - 0.45 : x + w + 0.05
        box(g, nx, 0, z + d - 0.45, 0.4, 0.45, 0.38, MAT.oak, 0.01)
        cyl(g, nx + 0.2, 0.45, z + d - 0.26, 0.06, 0.07, 0.02, MAT.brushed)
        cyl(g, nx + 0.2, 0.47, z + d - 0.26, 0.008, 0.008, 0.25, MAT.brushed, 8)
        cyl(g, nx + 0.2, 0.68, z + d - 0.26, 0.07, 0.1, 0.13, MAT.linen)
        box(g, left ? x - 0.62 : x + w + 0.07, 0, z + 0.2, 0.55, 0.008, 1.1, MAT.rug, 0.004)   // 침대 옆 러그
      }
      break
    }
    case 'desk': {
      box(g, x, 0.72, z, w, 0.025, d, MAT.oak, 0.006)
      for (const lx of [x + 0.04, x + w - 0.065]) {                                         // 철제 다리 프레임
        box(g, lx, 0, z + 0.04, 0.025, 0.72, 0.025, MAT.black, 0.006)
        box(g, lx, 0, z + d - 0.065, 0.025, 0.72, 0.025, MAT.black, 0.006)
        box(g, lx, 0.69, z + 0.04, 0.025, 0.025, d - 0.08, MAT.black, 0.006)
      }
      box(g, x + w / 2 - 0.3, 0.86, z + d - 0.16, 0.6, 0.36, 0.018, MAT.glassBlack, 0.006)    // 모니터
      box(g, x + w / 2 - 0.015, 0.745, z + d - 0.14, 0.03, 0.16, 0.02, MAT.brushed, 0.005)
      box(g, x + w / 2 - 0.1, 0.745, z + d - 0.2, 0.2, 0.008, 0.14, MAT.brushed, 0.004)
      box(g, x + w / 2 - 0.21, 0.745, z + 0.12, 0.42, 0.012, 0.13, MAT.white, 0.004)        // 키보드
      cyl(g, x + w - 0.18, 0.745, z + 0.2, 0.04, 0.04, 0.095, MAT.ceramic)                  // 머그컵
      box(g, x + 0.12, 0.745, z + 0.12, 0.21, 0.012, 0.28, MAT.linen, 0.003).rotation.y = 0.2
      chair(g, x + w / 2 - 0.24, z - 0.3, 0.48, 0.46, 1)
      break
    }
    case 'table': {
      box(g, x, 0.72, z, w, 0.03, d, MAT.oak, 0.008)
      for (const [lx, lz] of [[0.06, 0.06], [w - 0.105, 0.06], [0.06, d - 0.105], [w - 0.105, d - 0.105]]) box(g, x + lx, 0, z + lz, 0.045, 0.72, 0.045, MAT.oak, 0.01)
      chair(g, x + w / 2 - 0.22, z - 0.32, 0.44, 0.44, 1)
      chair(g, x + w / 2 - 0.22, z + d - 0.12, 0.44, 0.44, -1)
      cyl(g, x + w / 2, 0.75, z + d / 2, 0.11, 0.08, 0.04, MAT.ceramic)
      break
    }
    case 'closet': {
      // 붙박이장: 천장 가까이, 문 2짝 사이 틈 + 세로 손잡이
      const side = wallSide(f, W, D)
      box(g, x, 0, z, w, 2.2, d, MAT.white, 0.004)
      const faceX = side === '-x' ? x + w : side === '+x' ? x : null
      if (faceX != null) {
        flat(g, faceX - 0.0015, 0.05, z + d / 2 - 0.002, 0.003, 2.1, 0.004, MAT.seam)
        for (const s of [-1, 1]) box(g, faceX + (side === '-x' ? 0 : -0.015), 0.9, z + d / 2 + s * 0.04 - 0.006, 0.015, 0.35, 0.012, MAT.brushed, 0.004)
      }
      break
    }
    case 'kitchen': {
      // 하이그로시 하부장 + 인조대리석 상판 + 싱크볼·거위목 수전 + 인덕션 + 전자레인지 + 상부장 + 레인지후드
      const side = wallSide(f, W, D)
      const along = f.w < f.d ? 'z' : 'x'
      const L = along === 'z' ? d : w
      // 조리대 길이 방향으로 t~t+len, 폭 wid인 네모 (x, z, w, d)
      const at = (t, len, wid) => (along === 'z' ? [x + (w - wid) / 2, z + t, wid, len] : [x + t, z + (d - wid) / 2, len, wid])
      box(g, x, 0.1, z, w, 0.75, d, MAT.gloss, 0.004)
      flat(g, x + 0.02, 0, z + 0.02, w - 0.04, 0.1, d - 0.04, MAT.black)                     // 걸레받이
      for (let t = 0.6; t < L - 0.1; t += 0.6) {                                             // 문짝 틈 (60cm마다)
        const [gx, gz] = at(t, 0.004, along === 'z' ? w + 0.004 : d + 0.004)
        flat(g, gx, 0.12, gz, along === 'z' ? w + 0.004 : 0.004, 0.71, along === 'z' ? 0.004 : d + 0.004, MAT.seam)
      }
      box(g, x - 0.01, 0.85, z - 0.01, w + 0.02, 0.03, d + 0.02, MAT.stone, 0.004)
      const toWall = { '-x': [-1, 0], '+x': [1, 0], '-z': [0, -1], '+z': [0, 1] }[side]
      {
        const [sx, sz, sw, sd] = at(L * 0.2, 0.55, 0.42)                                     // 싱크볼
        flat(g, sx, 0.875, sz, sw, 0.006, sd, MAT.brushed)
        flat(g, sx + 0.02, 0.87, sz + 0.02, sw - 0.04, 0.008, sd - 0.04, MAT.black)
        const fx = sx + sw / 2 + toWall[0] * 0.24
        const fz = sz + sd / 2 + toWall[1] * 0.24
        cyl(g, fx, 0.88, fz, 0.018, 0.022, 0.32, MAT.steel, 16)                              // 수전 기둥
        const reach = 0.16                                                                   // 수전 꺾인 부분 (싱크 쪽으로)
        box(g, Math.min(fx, fx - toWall[0] * reach) - 0.01, 1.18, Math.min(fz, fz - toWall[1] * reach) - 0.01,
          Math.abs(toWall[0]) * reach + 0.02, 0.02, Math.abs(toWall[1]) * reach + 0.02, MAT.steel, 0.009)
      }
      const hasCook = L > 1.4
      if (hasCook) {
        const [cx, cz, cw, cd] = at(L - 0.68, 0.58, 0.5)
        box(g, cx, 0.875, cz, cw, 0.008, cd, MAT.glassBlack, 0.003)
        for (const [a, b] of [[0.15, 0.15], [0.42, 0.15], [0.28, 0.38]]) {
          const ring = new THREE.Mesh(new THREE.TorusGeometry(0.075, 0.003, 4, 40), MAT.brushed)
          ring.rotation.x = Math.PI / 2
          ring.position.set(along === 'z' ? cx + b * (cw / 0.5) : cx + a, 0.885, along === 'z' ? cz + a : cz + b * (cd / 0.5))
          g.add(ring)
        }
      }
      if (L > 1.9 || !hasCook) {                                                             // 전자레인지
        const [mx, mz] = at(hasCook ? L * 0.2 + 0.62 : L - 0.52, 0.48, 0.36)
        box(g, mx, 0.88, mz, along === 'z' ? 0.36 : 0.48, 0.27, along === 'z' ? 0.48 : 0.36, MAT.white, 0.012)
      }
      // 상부장 (1.45~2.15m)
      const up = 0.33
      const ux = side === '-x' ? x : side === '+x' ? x + w - up : x
      const uz = side === '-z' ? z : side === '+z' ? z + d - up : z
      const uw = along === 'z' ? up : w
      const ud = along === 'z' ? d : up
      box(g, ux, 1.45, uz, uw, 0.7, ud, MAT.gloss, 0.004)
      for (let t = 0.6; t < L - 0.1; t += 0.6) {
        if (along === 'z') flat(g, ux + (side === '-x' ? up : -0.001), 1.46, z + t, 0.002, 0.68, 0.004, MAT.seam)
        else flat(g, x + t, 1.46, uz + (side === '-z' ? up : -0.001), 0.004, 0.68, 0.002, MAT.seam)
      }
      if (hasCook) {                                                                         // 레인지후드: 인덕션 위, 상부장 밑
        const [hx, hz] = at(L - 0.7, 0.6, 0.45)
        const hw = along === 'z' ? 0.45 : 0.6
        const hd = along === 'z' ? 0.6 : 0.45
        const hxx = along === 'z' ? (side === '-x' ? x : x + w - 0.45) : hx
        const hzz = along === 'z' ? hz : side === '-z' ? z : z + d - 0.45
        box(g, hxx, 1.36, hzz, hw, 0.09, hd, MAT.brushed, 0.006)
      }
      break
    }
    case 'washer': {
      // 드럼세탁기 (싱크대 옆 빌트인 자리, 원룸 기본 옵션)
      box(g, x, 0, z, w, 0.85, d, MAT.white, 0.02)
      const side = wallSide(f, W, D)
      const fx = side === '-x' ? x + w + 0.005 : side === '+x' ? x - 0.005 : x + w / 2
      const fz = side === '-z' ? z + d + 0.005 : side === '+z' ? z - 0.005 : z + d / 2
      const ring = new THREE.Mesh(new THREE.TorusGeometry(0.17, 0.025, 12, 48), MAT.brushed)
      const glass = new THREE.Mesh(new THREE.CircleGeometry(0.16, 48), MAT.glassBlack)
      for (const m of [ring, glass]) {
        m.position.set(fx, 0.45, fz)
        m.rotation.y = side === '-x' ? Math.PI / 2 : side === '+x' ? -Math.PI / 2 : side === '+z' ? Math.PI : 0
        g.add(m)
      }
      break
    }
    case 'fridge': {
      // 빌트인 2도어 냉장고 (메탈 실버) + 문 틈 + 바 손잡이 (벽 반대쪽 면)
      box(g, x, 0, z, w, 1.85, d, MAT.brushed, 0.015)
      const side = wallSide(f, W, D)
      if (side === '+z' || side === '-z') {
        const fz = side === '+z' ? z - 0.004 : z + d
        const hz = side === '+z' ? z - 0.035 : z + d
        flat(g, x, 1.2, fz, w, 0.006, 0.004, MAT.black)
        box(g, x + w - 0.09, 0.75, hz, 0.025, 0.4, 0.035, MAT.steel, 0.01)
        box(g, x + w - 0.09, 1.27, hz, 0.025, 0.25, 0.035, MAT.steel, 0.01)
      } else {
        const fx = side === '+x' ? x - 0.004 : x + w
        const hx = side === '+x' ? x - 0.035 : x + w
        flat(g, fx, 1.2, z, 0.004, 0.006, d, MAT.black)
        box(g, hx, 0.75, z + d - 0.09, 0.035, 0.4, 0.025, MAT.steel, 0.01)
        box(g, hx, 1.27, z + d - 0.09, 0.035, 0.25, 0.025, MAT.steel, 0.01)
      }
      break
    }
    case 'toilet': {
      // 양변기(물탱크는 벽쪽) + 비데 시트
      box(g, x + 0.03, 0.38, z, w - 0.06, 0.38, 0.17, MAT.ceramic, 0.05)
      cyl(g, x + w / 2, 0, z + 0.42, 0.13, 0.11, 0.38, MAT.ceramic)
      cyl(g, x + w / 2, 0.38, z + 0.45, 0.19, 0.19, 0.05, MAT.ceramic, 40).scale.set(1, 1, 1.18)
      box(g, x + w / 2 - 0.12, 0.38, z + 0.16, 0.24, 0.07, 0.12, MAT.plastic, 0.02)
      break
    }
    case 'sink': {
      // 도기 세면대 + 반다리 + 수전 + 거울장 + 수건
      box(g, x - 0.03, 0.78, z, w + 0.06, 0.12, d + 0.04, MAT.ceramic, 0.04)
      cyl(g, x + w / 2, 0.55, z + 0.15, 0.06, 0.08, 0.23, MAT.ceramic)
      cyl(g, x + w / 2, 0.9, z + 0.06, 0.014, 0.018, 0.17, MAT.steel, 16)
      box(g, x - 0.05, 1.15, z, w + 0.1, 0.65, 0.12, MAT.white, 0.006)
      flat(g, x - 0.04, 1.16, z + 0.12, w + 0.08, 0.63, 0.004, MAT.mirror)
      box(g, x + w + 0.08, 1.0, z + 0.02, 0.36, 0.5, 0.025, MAT.linen, 0.01)
      break
    }
    case 'shower': {
      // 샤워부스: 강화유리 칸막이 + 해바라기 샤워기 + 배수구
      const leftWall = x < W / 2
      flat(g, x, 0, z, w, 0.01, d, MAT.marble)
      box(g, leftWall ? x + w - 0.01 : x, 0.01, z, 0.01, 1.95, d, MAT.glass, 0)
      box(g, leftWall ? x + w - 0.015 : x - 0.005, 0.01, z, 0.02, 1.95, 0.02, MAT.steel, 0.005)
      const hx = leftWall ? x + 0.06 : x + w - 0.06
      cyl(g, hx, 0.9, z + d - 0.06, 0.012, 0.012, 1.15, MAT.steel, 12)
      box(g, leftWall ? hx : hx - 0.3, 2.04, z + d - 0.075, 0.3, 0.015, 0.015, MAT.steel, 0.006)
      cyl(g, leftWall ? hx + 0.3 : hx - 0.3, 2.0, z + d - 0.07, 0.11, 0.11, 0.012, MAT.steel, 40)
      flat(g, x + w / 2 - 0.05, 0.011, z + d / 2 - 0.05, 0.1, 0.002, 0.1, MAT.brushed)
      break
    }
    case 'shoes': {
      // 신발장: 천장 가까이, 가운데 전신 거울
      box(g, x, 0, z, w, 2.2, d, MAT.white, 0.004)
      flat(g, x + w * 0.3, 0.3, z + d, w * 0.4, 1.7, 0.003, MAT.mirror)
      break
    }
    case 'sofa': {
      // 3인 패브릭 소파 + 러그 + 좌탁
      box(g, x, 0.12, z, w, 0.26, d, MAT.sofa, 0.05)
      box(g, x, 0.12, z + d - 0.2, w, 0.55, 0.2, MAT.sofa, 0.06)
      box(g, x, 0.12, z, 0.17, 0.48, d, MAT.sofa, 0.07)
      box(g, x + w - 0.17, 0.12, z, 0.17, 0.48, d, MAT.sofa, 0.07)
      const cw = (w - 0.34) / 3
      for (let i = 0; i < 3; i++) {
        box(g, x + 0.17 + i * cw + 0.005, 0.38, z + 0.03, cw - 0.01, 0.12, d - 0.25, MAT.sofa, 0.05)
        box(g, x + 0.17 + i * cw + 0.01, 0.5, z + d - 0.33, cw - 0.02, 0.38, 0.14, MAT.sofa, 0.06).rotation.x = -0.12
      }
      for (const [lx, lz] of [[0.07, 0.07], [w - 0.07, 0.07], [0.07, d - 0.07], [w - 0.07, d - 0.07]]) cyl(g, x + lx, 0, z + lz, 0.02, 0.015, 0.12, MAT.walnut, 12)
      box(g, x + 0.1, 0, z - 1.25, w - 0.2, 0.008, 1.1, MAT.rug, 0.004)
      box(g, x + w / 2 - 0.4, 0, z - 0.95, 0.8, 0.4, 0.45, MAT.oak, 0.01)
      break
    }
    case 'plant': plant(g, x + w / 2, z + d / 2); break
    case 'aircon': {
      // 벽걸이 에어컨 (높이 2.0m) + 아래 바람 나오는 틈
      box(g, x, 1.95, z, w, 0.29, d, MAT.plastic, 0.04)
      const side = wallSide(f, W, D)
      if (side === '-z' || side === '+z') flat(g, x + 0.06, 1.97, side === '-z' ? z + d - 0.003 : z - 0.001, w - 0.12, 0.03, 0.004, MAT.greyFabric)
      else flat(g, side === '-x' ? x + w - 0.003 : x - 0.001, 1.97, z + 0.06, 0.004, 0.03, d - 0.12, MAT.greyFabric)
      break
    }
  }
  g.traverse((o) => { if (o.isMesh) { o.castShadow = !o.material.transparent; o.receiveShadow = true } })
  group.add(g)
}

// 의자: dir = 1 이면 등받이가 앞(-z)쪽 → 책상(+z)을 바라봄
function chair(g, x, z, w, d, dir) {
  box(g, x, 0.44, z, w, 0.04, d, MAT.oak, 0.012)
  for (const [lx, lz] of [[0.03, 0.03], [w - 0.06, 0.03], [0.03, d - 0.06], [w - 0.06, d - 0.06]]) box(g, x + lx, 0, z + lz, 0.03, 0.44, 0.03, MAT.oak, 0.01)
  const bz = dir === 1 ? z + 0.01 : z + d - 0.04
  box(g, x + 0.03, 0.48, bz, 0.025, 0.36, 0.025, MAT.oak, 0.008)
  box(g, x + w - 0.055, 0.48, bz, 0.025, 0.36, 0.025, MAT.oak, 0.008)
  box(g, x + 0.02, 0.72, bz - 0.005, w - 0.04, 0.12, 0.035, MAT.oak, 0.012)
}

// 화분: 흰 도기 화분 + 줄기 + 넓은 잎 여러 장
export function plant(group, cx, cz) {
  cyl(group, cx, 0, cz, 0.15, 0.12, 0.34, MAT.pot)
  cyl(group, cx, 0.3, cz, 0.135, 0.135, 0.03, MAT.walnut)
  for (let i = 0; i < 9; i++) {
    const a = (i / 9) * Math.PI * 2 + Math.random() * 0.4
    const len = 0.35 + Math.random() * 0.25
    const stem = new THREE.Mesh(new THREE.CylinderGeometry(0.006, 0.008, len, 6), MAT.leaf)
    stem.position.set(cx + Math.cos(a) * len * 0.25, 0.34 + len / 2, cz + Math.sin(a) * len * 0.25)
    stem.rotation.set(Math.sin(a) * 0.5, 0, -Math.cos(a) * 0.5)
    group.add(stem)
    const leaf = new THREE.Mesh(new THREE.CircleGeometry(0.11 + Math.random() * 0.05, 16), MAT.leaf)
    leaf.position.set(cx + Math.cos(a) * len * 0.5, 0.34 + len, cz + Math.sin(a) * len * 0.5)
    leaf.rotation.set(-Math.PI / 2 + 0.6 * Math.cos(a), a, 0.6 * Math.sin(a))
    leaf.scale.set(1, 1.4, 1)
    leaf.castShadow = true
    group.add(leaf)
  }
}
