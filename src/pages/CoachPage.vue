<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useCoachHealth } from '../lib/useCoach.js'
import { problems } from '../data/problems.js'
import { analysis, buildCoachPayload, recommend, reviewPlan } from '../lib/coachApi.js'

const props = defineProps({ state: { type: Object, required: true } })
const emit = defineEmits(['back', 'open-problem'])

const { status } = useCoachHealth()
const planStart = ref(new Date())
function dayLabel(day) {
  const date = new Date(planStart.value)
  date.setDate(date.getDate() + day - 1)
  return date.getMonth() + 1 + '月' + date.getDate() + '日'
}
const minutes = ref(60)
const sendNotes = ref(true)
const loading = ref(false)
const error = ref('')
const result = ref(null)
const titles = new Map(problems.map((p) => [p.id, p.title]))
const titleOf = (id) => titles.get(id) || ''
const sessionCount = computed(() => (props.state?.sessions ?? []).length)
const isRule = (mode) => mode === 'RULE_FALLBACK'
const anyRule = computed(
  () =>
    result.value &&
    [result.value.analysis, result.value.recommend, result.value.plan].some((r) => isRule(r?.mode)),
)

async function generate() {
  if (loading.value) return
  const m = Math.round(Number(minutes.value))
  if (!Number.isFinite(m) || m < 1 || m > 480) {
    error.value = '每天分钟数需在 1–480 之间'
    return
  }
  loading.value = true
  error.value = ''
  const controller = new AbortController()
  inflight = controller
  try {
    const payload = buildCoachPayload(props.state, sendNotes.value)
    const s = controller.signal
    // 任一请求失败立即取消同批其余在途请求，并等全部结束后才解除 loading，杜绝重试重叠。
    const calls = [analysis(payload, s), recommend(payload, 3, s), reviewPlan(payload, m, s)].map((c) =>
      c.catch((e) => {
        controller.abort()
        throw e
      }),
    )
    const settled = await Promise.allSettled(calls)
    if (controller.signal.aborted && unmounted) return
    const failed =
      settled.find((x) => x.status === 'rejected' && x.reason?.name !== 'AbortError') ||
      settled.find((x) => x.status === 'rejected')
    if (failed) throw failed.reason
    const [a, r, p] = settled.map((x) => x.value)
    planStart.value = new Date()
    result.value = { analysis: a, recommend: r, plan: p }
  } catch (e) {
    if (!unmounted) error.value = e?.message || '生成失败，请重试'
  } finally {
    if (inflight === controller) inflight = null
    if (!unmounted) loading.value = false
  }
}
let inflight = null
let unmounted = false
onBeforeUnmount(() => {
  unmounted = true
  inflight?.abort()
})
const openProblem = (item) => emit('open-problem', { problemId: item.problemId, reason: item.reason })
</script>

<template>
  <section class="coach-page" :aria-busy="loading">
    <button class="coach-back" @click="$emit('back')">
      <span aria-hidden="true">‹</span>
      返回对话
    </button>
    <header class="page-header">
      <h1>总结建议</h1>
      <small class="coach-status" :data-status="status" role="status">● DeepSeek {{ status }}</small>
      <p class="page-subtitle">基于 {{ sessionCount }} 条训练记录生成个性化建议</p>
    </header>
    <p v-if="!sessionCount" class="coach-empty">还没有训练记录，也可以先生成新题推荐。</p>
    <div class="coach-form">
      <h3>每日可用时间</h3>
      <div class="difficulty-segment">
        <button
          v-for="n in [30, 60, 90]"
          :key="n"
          :disabled="loading"
          :aria-pressed="minutes === n"
          @click="minutes = n"
        >
          {{ n }} 分
        </button>
      </div>
      <label class="coach-field">
        <span>
          自定义时长
          <small>可填 1–480 分钟</small>
        </span>
        <span class="coach-minutes">
          <input
            v-model.number="minutes"
            type="number"
            min="1"
            max="480"
            inputmode="numeric"
            :disabled="loading"
          />
          分钟
        </span>
      </label>
      <label class="coach-toggle">
        <input
          v-model="sendNotes"
          type="checkbox"
          :true-value="false"
          :false-value="true"
          :disabled="loading"
        />
        <span>
          不发送笔记
          <small>关闭此选项会发送笔记，每条最多 200 字</small>
        </span>
      </label>
      <button class="primary-button coach-submit" :disabled="loading" :aria-busy="loading" @click="generate">
        <span v-if="loading" class="coach-spinner" aria-hidden="true" />
        <svg v-else viewBox="0 0 24 24" aria-hidden="true">
          <path d="M10 3Q11 11 19 12Q11 13 10 21Q9 13 1 12Q9 11 10 3ZM19 2V8M16 5H22" />
        </svg>
        {{ loading ? '生成中…' : '生成教练建议' }}
      </button>
      <p v-if="loading" class="coach-wait" role="status">正在分析训练档案…{{ status === '唤醒中' ? '服务唤醒中，首次约 1 分钟…' : '' }}</p>
    </div>
    <div v-if="error" class="coach-error" role="alert">
      <p>{{ error }}</p>
      <button class="secondary-button" :disabled="loading" @click="generate">重试</button>
    </div>
    <template v-if="loading">
      <div v-for="n in 3" :key="n" class="coach-skeleton" aria-hidden="true">
        <i />
        <i />
        <i />
        <i />
      </div>
    </template>
    <section v-if="!result && !loading" class="coach-preview">
      <h2>生成后可查看</h2>
      <div>
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 19V12M12 19V4M20 19V8" /></svg>
        <strong>薄弱专题分析</strong>
        <small>专题与高频错因</small>
      </div>
      <div>
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 4H21V20H3ZM8 9H16M8 14H13" /></svg>
        <strong>推荐题</strong>
        <small>新题与重做建议</small>
      </div>
      <div>
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 5H21V21H3ZM3 10H21M8 3V7M16 3V7" /></svg>
        <strong>7 天复习计划</strong>
        <small>每日任务与耗时</small>
      </div>
    </section>
    <template v-if="result && !loading">
      <p v-if="anyRule" class="coach-badge">标有「规则版」的内容由训练规则生成。</p>
      <article class="coach-card">
        <header class="coach-card-head">
          <span class="coach-step" aria-hidden="true">1</span>
          <h2>薄弱专题分析</h2>
          <span class="mode-badge" :class="isRule(result.analysis.mode) ? 'rule' : 'ai'">
            {{ isRule(result.analysis.mode) ? '规则版' : 'AI' }}
          </span>
        </header>
        <p class="coach-summary">{{ result.analysis.summary }}</p>
        <ul v-if="result.analysis.weakTopics?.length" class="coach-list">
          <li v-for="t in result.analysis.weakTopics.slice(0, 3)" :key="t.topicId">
            <strong>{{ t.name || t.topicId }}</strong>
            <span class="coach-meta">样本 {{ t.sampleSize }} 条</span>
            <p>{{ t.reason }}</p>
            <p v-if="t.evidenceProblemIds?.length" class="coach-meta">
              证据题：{{
                t.evidenceProblemIds.map((id) => (titleOf(id) ? `${titleOf(id)}（${id}）` : id)).join('、')
              }}
            </p>
          </li>
        </ul>
        <p v-else class="coach-meta">暂无可判断的薄弱专题，样本不足。</p>
        <h3>错因模式</h3>
        <ul v-if="result.analysis.errorPatterns?.length" class="coach-list">
          <li v-for="e in result.analysis.errorPatterns" :key="e.type">
            <strong>{{ e.type }}</strong>
            <span class="coach-meta">{{ e.count }} 次</span>
            <p>{{ e.advice }}</p>
          </li>
        </ul>
        <p v-else class="coach-meta">暂未记录错因。</p>
      </article>
      <article class="coach-card">
        <header class="coach-card-head">
          <span class="coach-step" aria-hidden="true">2</span>
          <h2>推荐题</h2>
          <span class="mode-badge" :class="isRule(result.recommend.mode) ? 'rule' : 'ai'">
            {{ isRule(result.recommend.mode) ? '规则版' : 'AI' }}
          </span>
        </header>
        <ul v-if="result.recommend.items?.length" class="coach-list">
          <li v-for="i in result.recommend.items.slice(0, 3)" :key="i.problemId">
            <span class="coach-kind" :class="i.kind === 'REDO' ? 'redo' : 'new'">
              {{ i.kind === 'REDO' ? '重做' : '新题' }}
            </span>
            <strong>{{ titleOf(i.problemId) || i.problemId }}</strong>
            <p class="coach-meta">{{ i.problemId }}</p>
            <p>{{ i.reason }}</p>
            <button v-if="titleOf(i.problemId)" class="secondary-button coach-open" @click="openProblem(i)">
              进入题目 ›
            </button>
          </li>
        </ul>
        <p v-else class="coach-meta">当前没有符合条件的候选题。</p>
      </article>
      <article class="coach-card">
        <header class="coach-card-head">
          <span class="coach-step" aria-hidden="true">3</span>
          <h2>7 天复习计划</h2>
          <span class="mode-badge" :class="isRule(result.plan.mode) ? 'rule' : 'ai'">
            {{ isRule(result.plan.mode) ? '规则版' : 'AI' }}
          </span>
        </header>
        <p v-if="!result.plan.days?.length" class="coach-meta">暂无复习安排。</p>
        <div class="coach-timeline">
          <div
            v-for="d in result.plan.days ?? []"
            :key="d.day"
            class="coach-day"
            :class="{ rest: !d.tasks.length }"
          >
            <span class="coach-day-dot" aria-hidden="true">{{ d.day }}</span>
            <div>
              <h3>
                第 {{ d.day }} 天 · {{ dayLabel(d.day) }}
                <span class="coach-meta">
                  {{ d.tasks.length ? `${d.tasks.length} 题 · ` : ''
                  }}{{ d.tasks.reduce((s, t) => s + t.estimatedMinutes, 0) }} 分钟
                </span>
              </h3>
              <ul v-if="d.tasks.length" class="coach-list">
                <li v-for="t in d.tasks" :key="t.problemId">
                  <span class="coach-kind" :class="t.action === 'REDO' ? 'redo' : 'new'">
                    {{ t.action === 'REDO' ? '重做' : '新题' }}
                  </span>
                  <strong>{{ titleOf(t.problemId) || t.problemId }}</strong>
                  <span class="coach-meta">约 {{ t.estimatedMinutes }} 分钟</span>
                  <p>{{ t.reason }}</p>
                </li>
              </ul>
              <p v-else class="coach-meta">休息或自由练习</p>
            </div>
          </div>
        </div>
      </article>
    </template>
  </section>
</template>
