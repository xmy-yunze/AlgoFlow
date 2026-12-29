<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import Bolt from './Bolt.vue'
const button = ref(null)
let frame
function position() {
  cancelAnimationFrame(frame)
  frame = requestAnimationFrame(() => {
    const el = button.value
    if (!el) return
    const base = innerHeight - parseFloat(getComputedStyle(el).bottom)
    let bottom = base
    for (const action of [
      ...document.querySelectorAll(
        '.primary-button,.draw-button,.confirm-training,.danger-button,.secondary-button,.topic-progress .ring,.ask-options,.details-button,.rating-card,.ask-link',
      ),
    ].reverse()) {
      const rect = action.getBoundingClientRect()
      if (rect.width && rect.bottom > bottom - 62 && rect.top < bottom + 8) bottom = rect.top - 8
    }
    el.style.translate = '0 ' + (bottom - base) + 'px'
  })
}
const observer = new ResizeObserver(position)
onMounted(() => {
  observer.observe(document.body)
  window.addEventListener('scroll', position)
  window.addEventListener('resize', position)
})
onUnmounted(() => {
  observer.disconnect()
  cancelAnimationFrame(frame)
  window.removeEventListener('scroll', position)
  window.removeEventListener('resize', position)
})
</script>
<template>
  <button class="fab" ref="button" aria-label="问 AI 教练"><Bolt /></button>
</template>
