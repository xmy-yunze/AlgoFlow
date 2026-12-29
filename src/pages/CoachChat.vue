<script setup>
import { nextTick, ref, watch } from 'vue'
import Bolt from '../components/Bolt.vue'
import { useCoachChat } from '../lib/useCoach.js'

const props = defineProps({ active: Boolean, state: Object, context: Object })
defineEmits(['summary'])
const { status, messages, draft, pending, waitText, error, clear, send, retry } = useCoachChat(props)
const log = ref(null),
  viewport = window.visualViewport
watch([pending, waitText, () => messages.value.length], scrollEnd)
function resize() {
  const root = document.documentElement.style
  root.setProperty('--chat-height', (viewport?.height ?? innerHeight) + 'px')
  root.setProperty('--chat-top', (viewport?.offsetTop ?? 0) + 'px')
  root.setProperty(
    '--keyboard',
    Math.max(0, innerHeight - (viewport?.height ?? innerHeight) - (viewport?.offsetTop ?? 0)) + 'px',
  )
}
function scrollEnd() {
  nextTick(() => {
    if (log.value) log.value.scrollTop = log.value.scrollHeight
  })
}
watch(
  () => props.active,
  (active, _, cleanup) => {
    if (!active) return
    resize()
    scrollEnd()
    viewport?.addEventListener('resize', resize)
    viewport?.addEventListener('scroll', resize)
    cleanup(() => {
      viewport?.removeEventListener('resize', resize)
      viewport?.removeEventListener('scroll', resize)
      document.documentElement.style.removeProperty('--keyboard')
    })
  },
  { immediate: true },
)
defineExpose({ send })
</script>
<template>
  <section class="chat">
    <header>
      <span class="avatar"><Bolt /></span>
      <div>
        <h1>AI 教练</h1>
        <small class="coach-status" :data-status="status" role="status">● DeepSeek {{ status }}</small>
      </div>
      <button class="summary-link" @click="$emit('summary')">总结建议</button>
    </header>
    <div class="quick">
      <button
        v-for="q in ['我最近哪里薄弱', '这题给个提示', '帮我排本周计划']"
        :key="q"
        :disabled="pending"
        @click="send(q)"
      >
        {{ q }}
      </button>
    </div>
    <div class="messages" ref="log" role="log" aria-live="polite">
      <div v-if="context.title" class="context">当前题目 · {{ context.title }}</div>
      <p v-if="!messages.length" class="bubble">
        {{
          context.title
            ? '想先看一点提示，还是一起检查你的思路？'
            : '你好！最近哪道题卡住了？把题目和你的思路发来，我们一起找突破口。'
        }}
      </p>
      <p v-for="(m, i) in messages" :key="i" class="bubble" :class="m.role">
        <small v-if="m.title">{{ m.title }}</small
        ><small v-if="m.mode === 'RULE_FALLBACK'">规则版</small>{{ m.content }}
      </p>
      <p v-if="pending" class="bubble"><span class="coach-spinner" /> {{ waitText }}</p>
      <p v-if="error" class="bubble" role="alert">
        {{ error }}
        <button class="chat-retry" @click="retry">重试</button>
      </p>
    </div>
    <button v-if="messages.length" class="clear-chat" @click="clear">清空对话</button>
    <form class="composer" @submit.prevent="send(draft)">
      <input
        aria-label="问教练"
        v-model="draft"
        maxlength="8000"
        placeholder="问教练任何问题…"
        enterkeyhint="send"
      />
      <button aria-label="发送" :disabled="pending || !draft.trim()">
        <svg viewBox="0 0 24 24"><path d="M12 20V4m-7 7 7-7 7 7" /></svg>
      </button>
    </form>
  </section>
</template>
