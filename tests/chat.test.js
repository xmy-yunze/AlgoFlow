import test from 'node:test'
import assert from 'node:assert/strict'
import { chat, buildCoachPayload } from '../src/lib/coachApi.js'

test('聊天使用独立接口，不附带训练笔记，不修改学习记录', async t => {
  const state = { sessions: [{ id: '1', problemId: 'LEETCODE:300', note: '私密笔记' }] }
  const payload = {
    messages: [{ role: 'user', content: '提示' }],
    context: { page: 'today', problemId: 'LEETCODE:300', ...buildCoachPayload(state, false) },
  }
  const answer = { mode: 'RULE_FALLBACK', reply: '先手推样例' }
  const request = t.mock.method(globalThis, 'fetch', async () => Response.json(answer))
  assert.deepEqual(await chat(payload), answer)
  const [url, options] = request.mock.calls[0].arguments
  assert.match(url, /\/api\/coach\/chat$/)
  assert.equal(options.method, 'POST')
  assert.equal(JSON.parse(options.body).context.sessions[0].note, '')
  assert.equal(state.sessions[0].note, '私密笔记')
})

test('清空聊天可中止请求', async t => {
  t.mock.method(globalThis, 'fetch', (_, {signal}) => new Promise((_, reject) => {
    signal.addEventListener('abort', () => reject(signal.reason))
  }))
  const controller = new AbortController()
  const response = chat({}, controller.signal)
  controller.abort()
  await assert.rejects(response, { name: 'AbortError' })
})
