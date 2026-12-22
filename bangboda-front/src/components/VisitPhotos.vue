<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { deleteVisitPhoto, getVisitPhoto, uploadVisitPhoto } from '../api/visits.js'

const props = defineProps({
  visitId: { type: [Number, String], required: true },
  photos: { type: Array, required: true },
  disabled: Boolean,
})
const emit = defineEmits(['busy', 'changed'])
const maxPhotos = 4
const maxBytes = 3 * 1024 * 1024
const selected = ref(null)
const selectionUrl = ref('')
const consent = ref(false)
const ownerConsent = ref(false) // 집주인·거주자 촬영 동의 (동의한 사진만 올리기로 함)
const input = ref(null)
const busy = ref(false)
const error = ref('')
const thumbnails = ref({})
const failed = ref({})
const retry = ref(0)
let active = true
const emptySlots = computed(() => Math.max(0, maxPhotos - props.photos.length - 1))

function clearSelection() {
  if (selectionUrl.value) URL.revokeObjectURL(selectionUrl.value)
  selectionUrl.value = ''
  selected.value = null
  consent.value = false
  ownerConsent.value = false
  if (input.value) input.value.value = ''
}

function chooseFile(event) {
  const file = event.target.files?.[0]
  clearSelection()
  error.value = ''
  if (!file) return
  if (!['image/jpeg', 'image/png'].includes(file.type) || !file.size || file.size > maxBytes) {
    error.value = '3 MiB 이하의 JPEG 또는 PNG 사진을 선택해 주세요.'
    return
  }
  selected.value = file
  selectionUrl.value = URL.createObjectURL(file)
}

watch([() => props.photos, retry], ([photos], _old, onCleanup) => {
  const controller = new AbortController()
  const urls = []
  onCleanup(() => {
    controller.abort()
    urls.forEach(url => URL.revokeObjectURL(url))
  })
  thumbnails.value = {}
  failed.value = {}
  for (const photo of photos) {
    getVisitPhoto(props.visitId, photo.id, controller.signal).then(blob => {
      if (controller.signal.aborted) return
      const url = URL.createObjectURL(blob)
      urls.push(url)
      thumbnails.value[photo.id] = url
    }).catch(() => {
      if (!controller.signal.aborted) failed.value[photo.id] = true
    })
  }
}, { immediate: true })

async function changePhotos(action) {
  if (busy.value || props.disabled) return
  busy.value = true
  emit('busy', true)
  error.value = ''
  try {
    await action()
  } catch (err) {
    if (active) error.value = err.message || '사진 요청을 처리하지 못했습니다.'
  } finally {
    if (active) {
      busy.value = false
      emit('busy', false)
    }
  }
}

function upload() {
  const file = selected.value
  if (!file || !ownerConsent.value || props.photos.length >= maxPhotos) return
  return changePhotos(async () => {
    const photo = await uploadVisitPhoto(props.visitId, file, consent.value)
    if (!active) return
    emit('changed', [...props.photos, photo])
    clearSelection()
  })
}

function remove(photoId) {
  return changePhotos(async () => {
    await deleteVisitPhoto(props.visitId, photoId)
    if (active) emit('changed', props.photos.filter(photo => photo.id !== photoId))
  })
}

onBeforeUnmount(() => {
  active = false
  clearSelection()
})
</script>

<template>
  <section class="photos" aria-labelledby="visit-photos-title">
    <header class="head">
      <div>
        <h2 id="visit-photos-title">방문 사진</h2>
        <p class="sub">집주인(거주자)에게 동의받은 사진만 올려 주세요. JPEG·PNG, 장당 3MB 이하</p>
      </div>
      <span class="count" :class="{ full: photos.length >= maxPhotos }">{{ photos.length }} / {{ maxPhotos }}장</span>
    </header>

    <p v-if="error" class="error" role="alert">{{ error }}</p>

    <ul class="grid">
      <li v-for="(photo, index) in photos" :key="photo.id" class="tile">
        <div class="frame">
          <img v-if="thumbnails[photo.id]" :src="thumbnails[photo.id]" :alt="`방문 사진 ${index + 1}`" />
          <button v-else-if="failed[photo.id]" type="button" class="frame-msg retry" @click="retry++">
            미리보기를 못 불러왔어요<br /><u>다시 불러오기</u>
          </button>
          <span v-else class="frame-msg">불러오는 중…</span>
        </div>
        <div class="foot">
          <span class="chip" :class="{ blue: photo.aiConsent }">{{ photo.aiConsent ? 'AI 분석에 사용' : 'AI 분석 안 함' }}</span>
          <button type="button" class="text-btn" :disabled="disabled || busy" @click="remove(photo.id)">삭제</button>
        </div>
      </li>

      <li v-if="selected" class="tile pending">
        <div class="frame">
          <img :src="selectionUrl" alt="올릴 사진 미리보기" />
          <span class="badge">올리기 전</span>
        </div>
        <div class="pending-body">
          <label class="consent required" :class="{ done: ownerConsent }">
            <input v-model="ownerConsent" type="checkbox" :disabled="disabled || busy" />
            <span><b>집주인 촬영 동의 받음</b> <em>필수</em></span>
          </label>
          <label class="consent">
            <input v-model="consent" type="checkbox" :disabled="disabled || busy" />
            AI 분석에도 이 사진 쓰기
          </label>
          <div class="actions">
            <button type="button" class="btn primary" :disabled="disabled || busy || !ownerConsent || photos.length >= maxPhotos" @click="upload">
              {{ busy ? '올리는 중…' : '올리기' }}
            </button>
            <button type="button" class="btn" :disabled="busy" @click="clearSelection">취소</button>
          </div>
        </div>
      </li>

      <li v-else-if="photos.length < maxPhotos" class="tile">
        <label class="add" :class="{ off: disabled || busy }">
          <input ref="input" type="file" class="file" accept="image/jpeg,image/png"
            :disabled="disabled || busy" @change="chooseFile" />
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <rect x="3" y="5" width="18" height="14" rx="2.5" stroke="currentColor" stroke-width="1.6" />
            <circle cx="12" cy="12" r="3.2" stroke="currentColor" stroke-width="1.6" />
            <path d="M8.5 5l1.2-2h4.6l1.2 2" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
          </svg>
          <strong>사진 추가</strong>
          <span>눌러서 사진 고르기</span>
        </label>
      </li>

      <li v-for="n in emptySlots" :key="'empty' + n" class="tile empty" aria-hidden="true">
        <div class="frame"></div>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; margin-bottom: 14px; }
.head h2 { margin: 0 0 4px; }
.sub { margin: 0; font-size: 14px; color: var(--sub); }
.count { flex: none; padding: 4px 10px; border-radius: 999px; background: var(--fill); font-size: 13px; font-weight: 600; color: var(--sub); }
.count.full { background: var(--accent-soft); color: var(--accent); }
.error { margin: 0 0 12px; padding: 10px 14px; border-radius: 8px; background: var(--red-soft); color: var(--red); font-size: 14px; }

.grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; margin: 0; padding: 0; list-style: none; }
.tile { display: flex; flex-direction: column; gap: 8px; min-width: 0; }
.frame { position: relative; aspect-ratio: 4 / 3; border-radius: 10px; overflow: hidden; background: var(--fill); border: 1px solid var(--line); }
.frame img { width: 100%; height: 100%; object-fit: cover; display: block; }
.frame-msg { position: absolute; inset: 0; display: grid; place-content: center; text-align: center; font-size: 13px; color: var(--sub); border: none; background: none; line-height: 1.5; }
.retry:hover { color: var(--accent); }
.foot { display: flex; justify-content: space-between; align-items: center; }

.add { aspect-ratio: 4 / 3; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; border: 1.5px dashed var(--border); border-radius: 10px; background: #fff; color: var(--accent); cursor: pointer; transition: background 0.12s, border-color 0.12s; }
.add:hover { background: var(--accent-soft); border-color: var(--accent); }
.add:focus-within { outline: 2px solid var(--accent); outline-offset: 2px; }
.add strong { font-size: 14px; color: var(--text); }
.add span { font-size: 13px; color: var(--sub); }
.add.off { opacity: 0.5; cursor: default; pointer-events: none; }
.file { position: absolute; width: 1px; height: 1px; opacity: 0; overflow: hidden; }

.pending .frame { border: 2px solid var(--accent); }
.badge { position: absolute; top: 8px; left: 8px; padding: 2px 8px; border-radius: 999px; background: var(--accent); color: #fff; font-size: 12px; font-weight: 600; }
.pending-body { display: grid; gap: 8px; }
.consent { display: flex; align-items: center; gap: 6px; font-size: 14px; cursor: pointer; }
.consent.required { align-items: center; white-space: nowrap; padding: 8px 10px; border-radius: 8px; background: var(--orange-soft); }
.consent.required.done { background: var(--accent-soft); }
.consent.required em { font-style: normal; font-size: 12px; font-weight: 600; color: var(--orange); }
.consent.required.done em { color: var(--accent); }
.consent.required b { font-size: 13px; font-weight: 600; }
.actions { display: flex; gap: 6px; }
.actions .btn { flex: 1; padding: 7px 10px; font-size: 13px; }

.empty .frame { background: var(--bg); border-style: dashed; }

@media (max-width: 720px) { .grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
