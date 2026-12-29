// AI 教练后端接口封装。不包含任何密钥。
const BASE = (import.meta.env?.VITE_COACH_API_BASE || 'http://localhost:8080').replace(/\/+$/, '').replace(/\/api$/i, '')
const TIMEOUT_MS = 60000
export const NOTE_LIMIT = 200

// 60 秒超时覆盖连接与完整响应体读取；可传入外部 signal 由调用方取消。
async function request(path, body, signal) {
  const controller = new AbortController()
  let timedOut = false
  const timer = setTimeout(() => { timedOut = true; controller.abort() }, TIMEOUT_MS)
  const onAbort = () => controller.abort()
  if (signal) { if (signal.aborted) controller.abort(); else signal.addEventListener('abort', onAbort, { once: true }) }
  const fail = error => {
    if (error?.name === 'AbortError' || controller.signal.aborted) {
      if (timedOut) return new Error('请求超时（60 秒），请确认教练服务已启动后重试')
      const e = new Error('请求已取消'); e.name = 'AbortError'; return e
    }
    return new Error('无法连接教练服务，请确认后端已启动（默认 http://localhost:8080）')
  }
  try {
    let res
    try {
      res = await fetch(`${BASE}/api${path}`, {
        method: body === undefined ? 'GET' : 'POST',
        headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
        signal: controller.signal,
      })
    } catch (error) { throw fail(error) }
    let data = null
    try { data = await res.json() } catch (error) {
      if (controller.signal.aborted || error?.name === 'AbortError' || error?.name === 'TypeError') throw fail(error)
      data = null
    }
    if (!res.ok) throw new Error(`教练服务返回错误（${res.status}）${data?.detail ? '：' + data.detail : ''}`)
    if (!data) throw new Error('教练服务返回了无法解析的数据')
    return data
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', onAbort)
  }
}

// 按后端 Session 契约（12 字段）组装，不修改原始 state。
export function toCoachSession(s, sendNotes = true) {
  return {
    id: s.id, problemId: s.problemId, recordedAt: s.recordedAt, verdict: s.verdict, source: s.source,
    assistanceLevel: s.assistanceLevel, selfRating: s.selfRating, masteryPercent: s.masteryPercent ?? null,
    durationSeconds: s.durationSeconds ?? null, errorTypes: Array.isArray(s.errorTypes) ? s.errorTypes.filter(t => typeof t === 'string' && t.trim()) : [],
    note: sendNotes && typeof s.note === 'string' ? s.note.slice(0, NOTE_LIMIT) : '',
    ...(s.updatedAt ? { updatedAt: s.updatedAt } : {}),
  }
}
export function buildCoachPayload(state, sendNotes = true) {
  return {
    sessions: (state?.sessions ?? []).map(s => toCoachSession(s, sendNotes)),
    legacyCompletedIds: [...(state?.legacyCompletedIds ?? state?.completedIds ?? [])],
  }
}

export const health = signal => request('/health', undefined, signal)
export const analysis = (payload, signal) => request('/coach/analysis', payload, signal)
export const recommend = (payload, count = 3, signal) => request('/coach/recommend', { ...payload, count }, signal)
export const reviewPlan = (payload, minutesPerDay = 60, signal) => request('/coach/review-plan', { ...payload, days: 7, minutesPerDay }, signal)
export const chat = (payload, signal) => request('/coach/chat', payload, signal)
