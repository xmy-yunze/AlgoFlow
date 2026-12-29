import test from 'node:test'
import assert from 'node:assert/strict'
import { effectScope, nextTick, reactive } from 'vue'
import { analysis, chat, health, recommend, reviewPlan } from '../src/lib/coachApi.js'
import { useCoachChat } from '../src/lib/useCoach.js'

function mockServer(t) {
  t.mock.timers.enable({ apis: ['setTimeout'] })
  const calls = []
  t.mock.method(globalThis, 'fetch', (url, options) => new Promise((resolve, reject) => {
    const { signal } = options
    signal.addEventListener('abort', () => reject(signal.reason))
    calls.push({ url, ...options, respond: (body, status = 200) => resolve(Response.json(body, { status })) })
  }))
  return calls
}

function setup(t) {
  const calls = mockServer(t)
  globalThis.window = new EventTarget()
  const props = reactive({ active: false, context: { title: '原题' }, state: {} })
  const scope = effectScope()
  const coach = scope.run(() => useCoachChat(props))
  t.after(() => {
    scope.stop()
    delete globalThis.window
  })
  return { calls, props, coach }
}

test('全部教练请求在 150 秒超时', async t => {
  const calls = mockServer(t)
  const results = [health(), analysis({}), recommend({}), reviewPlan({}), chat({})]
    .map(p => assert.rejects(p, /请求超时/))
  assert.equal(calls.length, 5)
  t.mock.timers.tick(149999)
  assert.ok(calls.every(c => !c.signal.aborted))
  t.mock.timers.tick(1)
  await Promise.all(results)
})

test('进入时预热，退出取消，再进入重新检查在线状态', async t => {
  const { calls, props, coach } = setup(t)
  assert.equal(calls.length, 0)
  props.active = true
  await nextTick()
  assert.equal(coach.status.value, '唤醒中')
  assert.match(calls[0].url, /\/api\/health$/)
  assert.equal(calls[0].method, 'GET')
  props.active = false
  await nextTick()
  assert.ok(calls[0].signal.aborted)
  props.active = true
  await nextTick()
  calls[1].respond({ status: 'UP', modelConfigured: true, mock: false })
  await new Promise(setImmediate)
  assert.equal(coach.status.value, '在线')
  window.dispatchEvent(new Event('focus'))
  calls[2].respond({}, 503)
  await new Promise(setImmediate)
  assert.equal(coach.status.value, '离线')
})

test('预热不阻塞对话，分段等待，超时后重发原请求且不重复气泡', async t => {
  const { calls, props, coach } = setup(t)
  props.active = true
  await nextTick()
  const sent = coach.send('提示')
  assert.equal(calls.length, 2)
  t.mock.timers.tick(9999)
  assert.equal(coach.waitText.value, '教练思考中…')
  t.mock.timers.tick(1)
  assert.equal(coach.waitText.value, '服务唤醒中，首次约 1 分钟…')
  t.mock.timers.tick(50000)
  assert.equal(coach.waitText.value, '快好了，再等一下…')
  t.mock.timers.tick(90000)
  await sent
  assert.match(coach.error.value, /超时/)
  assert.equal(coach.status.value, '离线')
  props.context.title = '新题'
  coach.draft.value = '下一条'
  const retry = coach.retry()
  coach.retry()
  assert.equal(calls.length, 3)
  assert.equal(calls[2].body, calls[1].body)
  assert.equal(coach.waitText.value, '教练思考中…')
  assert.equal(coach.error.value, '')
  calls[2].respond({ mode: 'AI', reply: '先读题' })
  await retry
  assert.equal(coach.status.value, '在线')
  assert.equal(coach.draft.value, '下一条')
  assert.deepEqual(coach.messages.value.map(m => m.content), ['提示', '先读题'])
})

test('服务错误可重试，清空会中止重试并清除计时和失败记录', async t => {
  const { calls, coach } = setup(t)
  const sent = coach.send('问题')
  calls[0].respond({}, 503)
  await sent
  assert.match(coach.error.value, /503/)
  const retry = coach.retry()
  coach.clear()
  await retry
  assert.ok(calls[1].signal.aborted)
  t.mock.timers.tick(61000)
  assert.equal(coach.pending.value, false)
  assert.equal(coach.error.value, '')
  assert.equal(coach.messages.value.length, 0)
  coach.retry()
  assert.equal(calls.length, 2)
})

test('模拟 66 秒冷启动加 50 秒生成，首次发送即可成功', async t => {
  const { calls, props, coach } = setup(t)
  props.active = true
  await nextTick()
  const sent = coach.send('给个提示')
  t.mock.timers.tick(66000)
  calls[0].respond({ status: 'UP', modelConfigured: true, mock: false })
  await new Promise(setImmediate)
  assert.equal(coach.status.value, '在线')
  assert.equal(coach.pending.value, true)
  t.mock.timers.tick(50000)
  calls[1].respond({ mode: 'AI', reply: '手推样例' })
  await sent
  assert.equal(coach.messages.value.at(-1).content, '手推样例')
  assert.equal(coach.pending.value, false)
  assert.equal(coach.error.value, '')
})
