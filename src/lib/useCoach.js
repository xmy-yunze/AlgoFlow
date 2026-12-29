import { onScopeDispose, ref, shallowRef, watch } from 'vue'
import { buildCoachPayload, chat, health } from './coachApi.js'

export function useCoachHealth(active = () => true) {
  const status = shallowRef('离线')
  let check
  function report(online) {
    // 对话结果比尚未完成的预热更有参考价值。
    check?.abort()
    check = null
    status.value = online ? '在线' : '离线'
  }
  async function refresh() {
    if (check) return
    check = new AbortController()
    const { signal } = check
    status.value = '唤醒中'
    try {
      const data = await health(signal)
      if (!signal.aborted) report(data.status === 'UP' && data.modelConfigured && !data.mock)
    } catch {
      if (!signal.aborted) report(false)
    }
  }
  watch(active, (visible, _, cleanup) => {
    if (!visible) return
    refresh()
    window.addEventListener('focus', refresh)
    cleanup(() => {
      check?.abort()
      check = null
      window.removeEventListener('focus', refresh)
    })
  }, { immediate: true })
  return { status, report }
}

export function useCoachChat(props) {
  const { status, report } = useCoachHealth(() => props.active)
  const messages = ref([])
  const draft = shallowRef('')
  const pending = shallowRef(false)
  const waitText = shallowRef('')
  const error = shallowRef('')
  let failedPayload
  let request

  function clear() {
    request?.abort()
    request = null
    failedPayload = null
    messages.value = []
    pending.value = false
    error.value = ''
    draft.value = ''
  }
  onScopeDispose(clear)

  function send(text) {
    const content = text.trim()
    if (!content) return
    draft.value = ''
    messages.value.push({ role: 'user', content, title: props.context.title })
    const history = messages.value.slice(-20).map(({ role, content, title }) => ({
      role,
      content: (title && title !== props.context.title ? '《' + title + '》\n' : '')
        .concat(content)
        .slice(0, 16000),
    }))
    return submit({
      messages: history,
      context: { ...props.context, ...buildCoachPayload(props.state, false) },
    })
  }

  function retry() {
    if (failedPayload && !pending.value) return submit(failedPayload)
  }

  async function submit(payload) {
    request?.abort()
    const controller = new AbortController()
    request = controller
    failedPayload = null
    error.value = ''
    pending.value = true
    waitText.value = '教练思考中…'
    const waking = setTimeout(() => { waitText.value = '服务唤醒中，首次约 1 分钟…' }, 10000)
    const almost = setTimeout(() => { waitText.value = '快好了，再等一下…' }, 60000)
    function stopTimers() {
      clearTimeout(waking)
      clearTimeout(almost)
    }
    controller.signal.addEventListener('abort', stopTimers, { once: true })
    try {
      const { reply, mode } = await chat(payload, controller.signal)
      if (controller.signal.aborted) return
      if (!reply) throw new Error('教练没有返回内容，请再试一次。')
      report(mode === 'AI')
      messages.value.push({ role: 'assistant', content: reply, mode })
    } catch (e) {
      if (controller.signal.aborted) return
      report(false)
      failedPayload = payload
      error.value = e.message || '发送失败'
    } finally {
      stopTimers()
      if (request === controller) {
        request = null
        pending.value = false
      }
    }
  }
  return { status, messages, draft, pending, waitText, error, clear, send, retry }
}
