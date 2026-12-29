<script setup>
import { ref, useId, onMounted, onUnmounted, nextTick } from 'vue'
defineProps({ title: { type: String, required: true }, description: { type: String, default: '选择后，点击页面上的确认训练才会保存' } })
const emit = defineEmits(['close'])
const dialog = ref(null), closeButton = ref(null), id = useId()
let previousFocus, scrollX, scrollY, previousStyles
const styleNames = ['position', 'top', 'left', 'right', 'overflow', 'paddingRight']
function trapFocus(event) {
  if (event.key !== 'Tab') return
  const targets = [...dialog.value.querySelectorAll('button:not(:disabled), [href], [tabindex="0"]')]
  if (!targets.length) return
  event.preventDefault()
  const index = targets.indexOf(document.activeElement)
  const next = index < 0 ? (event.shiftKey ? targets.length - 1 : 0) : (index + (event.shiftKey ? -1 : 1) + targets.length) % targets.length
  targets[next].focus({ preventScroll: true })
}
function outsideClick(event) {
  if (event.target !== dialog.value) return
  const box = dialog.value.getBoundingClientRect()
  if (event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom) emit('close')
}
onMounted(() => {
  previousFocus = document.activeElement; scrollX = window.scrollX; scrollY = window.scrollY
  previousStyles = Object.fromEntries(styleNames.map(name => [name, document.body.style[name]]))
  const scrollbar = innerWidth - document.documentElement.clientWidth
  const padding = parseFloat(getComputedStyle(document.body).paddingRight) || 0
  Object.assign(document.body.style, { position: 'fixed', top: `-${scrollY}px`, left: `-${scrollX}px`, right: '0', overflow: 'hidden', paddingRight: `${padding + scrollbar}px` })
  dialog.value.showModal(); closeButton.value.focus({ preventScroll: true })
})
onUnmounted(async () => {
  dialog.value?.close()
  if (previousStyles) Object.assign(document.body.style, previousStyles)
  window.scrollTo({ left: scrollX ?? 0, top: scrollY ?? 0, behavior: 'instant' })
  await nextTick()
  if (previousFocus?.isConnected) previousFocus.focus({ preventScroll: true })
})
</script>

<template>
  <Teleport to="body">
    <dialog
      ref="dialog"
      class="bottom-sheet"
      aria-modal="true"
      :aria-labelledby="`${id}-title`"
      @cancel.prevent="emit('close')"
      @keydown="trapFocus"
      @click="outsideClick"
    >
      <div class="sheet-handle" aria-hidden="true" />
      <header class="sheet-header">
        <div>
          <h2 :id="`${id}-title`">{{ title }}</h2>
          <p v-if="description">{{ description }}</p>
        </div>
        <button
          ref="closeButton"
          type="button"
          class="sheet-close"
          aria-label="关闭选择"
          @click="emit('close')"
        >
          <svg viewBox="0 0 20 20" aria-hidden="true"><path d="m6 6 8 8M14 6l-8 8" /></svg>
        </button>
      </header>
      <div class="sheet-content"><slot /></div>
    </dialog>
  </Teleport>
</template>
