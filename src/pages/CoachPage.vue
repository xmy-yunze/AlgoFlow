<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { problems } from '../data/problems.js'
import { analysis, buildCoachPayload, recommend, reviewPlan } from '../lib/coachApi.js'

const props = defineProps({ state: { type: Object, required: true } })
const emit = defineEmits(['back', 'open-problem'])

const minutes = ref(60)
const sendNotes = ref(true)
const loading = ref(false)
const error = ref('')
const result = ref(null)
const titles = new Map(problems.map(p => [p.id, p.title]))
const titleOf = id => titles.get(id) || ''
const sessionCount = computed(() => (props.state?.sessions ?? []).length)
const isRule = mode => mode === 'RULE_FALLBACK'
const anyRule = computed(() => result.value && [result.value.analysis, result.value.recommend, result.value.plan].some(r => isRule(r?.mode)))

async function generate() {
  if (loading.value) return
  const m = Math.round(Number(minutes.value))
  if (!Number.isFinite(m) || m < 1 || m > 480) { error.value = '每天分钟数需在 1–480 之间'; return }
  loading.value = true; error.value = ''
  const controller = new AbortController()
  inflight = controller
  try {
    const payload = buildCoachPayload(props.state, sendNotes.value)
    const s = controller.signal
    // 任一请求失败立即取消同批其余在途请求，并等全部结束后才解除 loading，杜绝重试重叠。
    const calls = [analysis(payload, s), recommend(payload, 3, s), reviewPlan(payload, m, s)].map(c => c.catch(e => { controller.abort(); throw e }))
    const settled = await Promise.allSettled(calls)
    if (controller.signal.aborted && unmounted) return
    const failed = settled.find(x => x.status === 'rejected' && x.reason?.name !== 'AbortError') || settled.find(x => x.status === 'rejected')
    if (failed) throw failed.reason
    const [a, r, p] = settled.map(x => x.value)
    result.value = { analysis: a, recommend: r, plan: p }
  } catch (e) { if (!unmounted) error.value = e?.message || '生成失败，请重试' } finally {
    if (inflight === controller) inflight = null
    if (!unmounted) loading.value = false
  }
}
let inflight = null
let unmounted = false
onBeforeUnmount(() => { unmounted = true; inflight?.abort() })
const openProblem = item => emit('open-problem', { problemId: item.problemId, reason: item.reason })
</script>
<template>
<section class="coach-page">
  <button class="coach-back" @click="$emit('back')">← 返回我的</button>
  <h1>AI 教练</h1>
  <p class="coach-intro">根据你的训练档案生成薄弱点分析、推荐题与 7 天复习计划。</p>
  <p v-if="!sessionCount" class="coach-empty">还没有训练记录。先完成几道题并记录训练，教练建议会更准确；现在也可以生成探索性新题推荐。</p>
  <div class="coach-form">
    <label>每天可用分钟数<input v-model.number="minutes" type="number" min="1" max="480" inputmode="numeric" /></label>
    <label class="coach-toggle"><input v-model="sendNotes" type="checkbox" :true-value="false" :false-value="true" />不发送笔记（每条笔记最多发送 200 字）</label>
    <button class="primary-button coach-submit" :disabled="loading" @click="generate">{{ loading ? '生成中…' : '一键生成' }}</button>
  </div>
  <div v-if="error" class="coach-error" role="alert"><p>{{ error }}</p><button class="secondary-button" :disabled="loading" @click="generate">重试</button></div>
  <template v-if="result">
    <p v-if="anyRule" class="coach-badge">规则版（mock，未接真模型）· 以下为确定性规则结果，非 AI 分析</p>
    <article class="coach-card">
      <h2>薄弱专题</h2>
      <p class="coach-summary">{{ result.analysis.summary }}</p>
      <ul v-if="result.analysis.weakTopics?.length" class="coach-list">
        <li v-for="t in result.analysis.weakTopics.slice(0, 3)" :key="t.topicId"><strong>{{ t.name || t.topicId }}</strong><span class="coach-meta">样本 {{ t.sampleSize }} 条</span><p>{{ t.reason }}</p><p v-if="t.evidenceProblemIds?.length" class="coach-meta">证据题：{{ t.evidenceProblemIds.map(id => titleOf(id) ? `${titleOf(id)}（${id}）` : id).join('、') }}</p></li>
      </ul>
      <p v-else class="coach-meta">暂无可判断的薄弱专题，样本不足。</p>
      <h3>错因模式</h3>
      <ul v-if="result.analysis.errorPatterns?.length" class="coach-list">
        <li v-for="e in result.analysis.errorPatterns" :key="e.type"><strong>{{ e.type }}</strong><span class="coach-meta">{{ e.count }} 次</span><p>{{ e.advice }}</p></li>
      </ul>
      <p v-else class="coach-meta">暂未记录错因。</p>
    </article>
    <article class="coach-card">
      <h2>推荐题</h2>
      <ul v-if="result.recommend.items?.length" class="coach-list">
        <li v-for="i in result.recommend.items.slice(0, 3)" :key="i.problemId"><strong>{{ titleOf(i.problemId) || i.problemId }}</strong><span class="coach-kind" :class="i.kind === 'REDO' ? 'redo' : 'new'">{{ i.kind === 'REDO' ? '重做' : '新题' }}</span><p class="coach-meta">{{ i.problemId }}</p><p>{{ i.reason }}</p><button v-if="titleOf(i.problemId)" class="secondary-button coach-open" @click="openProblem(i)">进入题目</button></li>
      </ul>
      <p v-else class="coach-meta">当前没有符合条件的候选题。</p>
    </article>
    <article class="coach-card">
      <h2>7 天计划</h2>
      <div v-for="d in result.plan.days ?? []" :key="d.day" class="coach-day">
        <h3>第 {{ d.day }} 天 <span class="coach-meta">{{ d.tasks.reduce((s, t) => s + t.estimatedMinutes, 0) }} 分钟</span></h3>
        <ul v-if="d.tasks.length" class="coach-list"><li v-for="t in d.tasks" :key="t.problemId"><strong>{{ titleOf(t.problemId) || t.problemId }}</strong><span class="coach-kind" :class="t.action === 'REDO' ? 'redo' : 'new'">{{ t.action === 'REDO' ? '重做' : '新题' }}</span><span class="coach-meta">约 {{ t.estimatedMinutes }} 分钟</span><p>{{ t.reason }}</p></li></ul>
        <p v-else class="coach-meta">休息或自由练习</p>
      </div>
    </article>
  </template>
</section>
</template>
