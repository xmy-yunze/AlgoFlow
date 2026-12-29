<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import Bolt from '../components/Bolt.vue'
import { buildCoachPayload, chat, health } from '../lib/coachApi.js'

const props = defineProps({ active: Boolean, state: Object, context: Object })
defineEmits(['summary'])
const online = ref(false),
  messages = ref([]),
  draft = ref(''),
  pending = ref(false)
const log = ref(null),
  viewport = window.visualViewport
let request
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
    const check = new AbortController()
    async function refresh() {
      try {
        const status = await health(check.signal)
        online.value = status.status === 'UP' && status.modelConfigured && !status.mock
      } catch {
        if (!check.signal.aborted) online.value = false
      }
    }
    refresh()
    window.addEventListener('focus', refresh)
    resize()
    scrollEnd()
    viewport?.addEventListener('resize', resize)
    viewport?.addEventListener('scroll', resize)
    cleanup(() => {
      check.abort()
      window.removeEventListener('focus', refresh)
      viewport?.removeEventListener('resize', resize)
      viewport?.removeEventListener('scroll', resize)
      document.documentElement.style.removeProperty('--keyboard')
    })
  },
  { immediate: true },
)
function clear() {
  request?.abort()
  messages.value = []
  pending.value = false
  draft.value = ''
}
onBeforeUnmount(clear)
async function send(text) {
  const content = text.trim()
  if (!content) return
  if (pending.value) request?.abort()
  const controller = new AbortController()
  request = controller
  pending.value = true
  draft.value = ''
  messages.value.push({ role: 'user', content, title: props.context.title })
  scrollEnd()
  try {
    const history = messages.value
      .filter((m) => !m.error)
      .slice(-20)
      .map(({ role, content, title }) => ({
        role,
        content: (title && title !== props.context.title ? '《' + title + '》\n' : '')
          .concat(content)
          .slice(0, 16000),
      }))
    const { reply, mode } = await chat(
      { messages: history, context: { ...props.context, ...buildCoachPayload(props.state, false) } },
      controller.signal,
    )
    if (!reply) throw new Error('教练没有返回内容，请再试一次。')
    if (!controller.signal.aborted) messages.value.push({ role: 'assistant', content: reply, mode })
  } catch (error) {
    if (!controller.signal.aborted) {
      online.value = false
      messages.value.push({ role: 'assistant', content: error.message, error: true })
    }
  } finally {
    if (request === controller) {
      pending.value = false
      scrollEnd()
    }
  }
}
defineExpose({ send })
</script>
<template>
  <section class="chat">
    <header>
      <span class="avatar"><Bolt /></span>
      <div>
        <h1>AI 教练</h1>
        <small :class="{ success: online }">● DeepSeek {{ online ? '在线' : '离线' }}</small>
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
      <p v-if="pending" class="bubble"><span class="coach-spinner" /> 正在思考…</p>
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
