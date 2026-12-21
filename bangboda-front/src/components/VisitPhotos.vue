<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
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
const input = ref(null)
const busy = ref(false)
const error = ref('')
const thumbnails = ref({})
const failed = ref({})
const retry = ref(0)
let active = true

function clearSelection() {
  if (selectionUrl.value) URL.revokeObjectURL(selectionUrl.value)
  selectionUrl.value = ''
  selected.value = null
  consent.value = false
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
  if (!file || props.photos.length >= maxPhotos) return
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
  <section aria-labelledby="visit-photos-title">
    <h2 id="visit-photos-title">방문 사진</h2>
    <p>{{ photos.length }}/{{ maxPhotos }}장 · JPEG 또는 PNG · 장당 3 MiB 이하</p>
    <p v-if="error" role="alert">{{ error }}</p>

    <fieldset :disabled="disabled || busy">
      <legend>사진 추가</legend>
      <label>
        사진 선택
        <input ref="input" type="file" accept="image/jpeg,image/png"
          :disabled="photos.length >= maxPhotos" @change="chooseFile" />
      </label>
      <div v-if="selected">
        <img :src="selectionUrl" alt="선택한 사진 미리보기" />
        <label><input v-model="consent" type="checkbox" /> 이 사진을 AI 분석에 사용합니다</label>
        <button type="button" :disabled="photos.length >= maxPhotos" @click="upload">사진 올리기</button>
        <button type="button" @click="clearSelection">선택 취소</button>
      </div>
    </fieldset>

    <ul v-if="photos.length">
      <li v-for="photo in photos" :key="photo.id">
        <img v-if="thumbnails[photo.id]" :src="thumbnails[photo.id]" alt="저장된 방문 사진" />
        <button v-else-if="failed[photo.id]" type="button" @click="retry++">미리보기 다시 불러오기</button>
        <span v-else>미리보기 불러오는 중</span>
        <span>{{ photo.aiConsent ? 'AI 분석 동의' : 'AI 분석 미동의' }}</span>
        <button type="button" :disabled="disabled || busy" @click="remove(photo.id)">사진 삭제</button>
      </li>
    </ul>
  </section>
</template>

<style scoped>
img {
  display: block;
  width: min(100%, 220px);
  max-height: 180px;
  object-fit: contain;
  object-position: left center;
}
ul {
  display: flex;
  flex-wrap: wrap;
  gap: 1rem;
  padding: 0;
  list-style: none;
}
li {
  display: grid;
  gap: 0.35rem;
  align-content: start;
}
</style>
