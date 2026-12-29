<script setup>
import Bolt from './components/Bolt.vue'
import CoachChat from './pages/CoachChat.vue'
import CoachButton from './components/CoachButton.vue'
import { dailyActivity } from './lib/dailyActivity.js'
import { ensureTrainingChoice } from './lib/trainingChoice.js'
import { restoreRandomSnapshot } from './lib/randomSnapshot.js'
import ConfirmDialog from './components/ConfirmDialog.vue'
import ClearDataDialog from './components/ClearDataDialog.vue'
import { clearAppData } from './lib/clearData.js'
import BackupImport from './components/BackupImport.vue'
import { planImport } from './lib/backupImport.js'
import CompletionCelebration from './components/CompletionCelebration.vue'
import { learningStatistics } from './lib/statistics.js'
import LearningStatistics from './components/LearningStatistics.vue'
import AppShell from './components/AppShell.vue'
import TodayPage from './pages/TodayPage.vue'
import StudyActivity from './components/StudyActivity.vue'
import BottomSheet from './components/BottomSheet.vue'
import TrainingCalendar from './components/TrainingCalendar.vue'
import ProblemLibrary from './components/ProblemLibrary.vue'
import PracticePage from './pages/PracticePage.vue'
import TrainingSettingsPage from './pages/TrainingSettingsPage.vue'
import ReviewPage from './pages/ReviewPage.vue'
import ProfilePage from './pages/ProfilePage.vue'
import CoachPage from './pages/CoachPage.vue'
import PracticeForm from './components/PracticeForm.vue'
import { appendSession, editSession, deleteSession } from './lib/practice.js'
import SmoothSelect from './components/SmoothSelect.vue'
import TopicPicker from './components/TopicPicker.vue'
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { problems, topics, topicGroups, difficulties, topicName, topicPath } from './data/problems.js'
import {
  candidates,
  drawRandom,
  ensureDaily,
  loadState,
  localDate,
  saveState,
  toggleCompleted,
} from './lib/recommendations.js'

// 使用适配器，浏览器禁用 localStorage 时也能正常显示页面。
const storage = {
  getItem: (key) => window.localStorage.getItem(key),
  setItem: (key, value) => window.localStorage.setItem(key, value),
}
const loaded = loadState(storage)
const state = ref(loaded.state)
const warning = ref(loaded.warning)
const date = ref(localDate())
const panel = ref('')
const libraryView = ref(null)
const browsingLibrary = ref(false)
const trainingSettingsOpen = ref(false)
const randomTopic = ref('')
const randomDifficulty = ref('')
const randomProblem = ref(null)
const randomAttempted = ref(false)
const randomRestoreMessage = ref('')
const randomResultFilters = ref(null)
const draftSettings = ref({ ...state.value.settings })
const training = ref(null)
const trainingMessage = ref('')
try {
  const saved = JSON.parse(storage.getItem('algoflow:v1:training-choice'))
  training.value = saved
} catch {}
function saveTraining() {
  try {
    storage.setItem('algoflow:v1:training-choice', JSON.stringify(training.value))
  } catch {
    warning.value = '训练选择保存失败，刷新后可能丢失。'
  }
}
function ensureTraining() {
  const next = ensureTrainingChoice(training.value, localDate(), state.value.completedIds)
  if (next === training.value) return
  training.value = next
  saveTraining()
}
function confirmTraining() {
  refreshDay()
  const problem = drawRandom(draftSettings.value, state.value.completedIds)
  if (!problem) {
    trainingMessage.value = '没有符合条件的未完成题目，请调整后再确定。'
    return false
  }
  state.value.settings = { ...draftSettings.value }
  training.value = { date: localDate(), problemId: problem.id, confirmed: true, ...draftSettings.value }
  trainingMessage.value = '已确定训练：以后每天继续按此专题与难度推荐，直到你主动切换。'
  persist()
  saveTraining()
  return true
}
const trainingReason = computed(() =>
  training.value?.confirmed
    ? `按你确认的「${topicPath(training.value.topicId)} / ${training.value.difficulty}」推荐。`
    : '尚未确定专题训练，从全部未完成题目中随机推荐。',
)
const dailyProblem = computed(() => problems.find((p) => p.id === training.value?.problemId))
const selectedProblem = computed(() => (panel.value === 'daily' ? dailyProblem.value : randomProblem.value))
const groupedOptions = topicGroups.map((group) => ({
  ...group,
  options: topics.filter((t) => t.id === group.id || t.ancestorIds.includes(group.id)),
}))
const topicCount = (id) => problems.filter((p) => p.topicIds.includes(id)).length
const optionLabel = (topic) =>
  `${'　'.repeat(Math.max(0, topic.depth - 1))}${topic.depth === 0 ? '全部' + topic.name : topic.name}`
const remaining = computed(
  () =>
    candidates({ topicId: randomTopic.value, difficulty: randomDifficulty.value }, state.value.completedIds)
      .length,
)
const todayLabel = computed(() =>
  new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' }).format(
    new Date(`${date.value}T12:00:00`),
  ),
)
const activity = computed(() => dailyActivity(state.value.sessions ?? [], date.value))
const isTodayCompleted = (p) =>
  !!p && training.value?.date === date.value && activity.value.completedIds.includes(p.id)
function persist() {
  const error = saveState(storage, state.value)
  if (error) warning.value = error
}
function syncStoredState() {
  const saved = loadState(storage)
  if (saved.warning) {
    warning.value = saved.warning
    return
  }
  state.value = saved.state
  try {
    training.value = JSON.parse(storage.getItem('algoflow:v1:training-choice'))
  } catch {}
}
function refreshDay() {
  const today = localDate()
  if (today !== date.value) {
    syncStoredState()
    date.value = today
    celebrate.value = false
    trainingMessage.value = ''
  }
  ensureTraining()
  state.value = ensureDaily(state.value, date.value)
  persist()
}
function resumeDay() {
  syncStoredState()
  refreshDay()
}
function updateSettings() {
  refreshDay()
}
function openPanel(value) {
  refreshDay()
  panel.value = value
}
function randomDraw() {
  randomRestoreMessage.value = ''
  refreshDay()
  randomProblem.value = drawRandom(
    { topicId: randomTopic.value, difficulty: randomDifficulty.value },
    state.value.completedIds,
    randomProblem.value?.id,
  )
  randomResultFilters.value = { topicId: randomTopic.value, difficulty: randomDifficulty.value }
  randomAttempted.value = true
}
function resetRandomResult() {
  randomRestoreMessage.value = ''
  randomProblem.value = null
  randomAttempted.value = false
}
function complete(problem) {
  refreshDay()
  state.value = toggleCompleted(state.value, problem.id)
  persist()
}
const reason = computed(() => {
  if (!selectedProblem.value) return ''
  if (panel.value === 'daily') return `${trainingReason.value}${selectedProblem.value.focus}`
  const filter = randomResultFilters.value
  return `从「${filter?.topicId ? topicPath(filter.topicId) : '全部专题'} / ${filter?.difficulty || '全部难度'}」的未完成题目中随机抽取，不改变每日推荐。${selectedProblem.value.focus}`
})
const recording = ref(false)
const editingSession = ref(null)
const viewingSession = ref(null)
const pendingDelete = ref(null)
const deleteError = ref('')
const deletingRecord = ref(false)
const detailBackButton = ref(null)
const deleteFocusFallback = () => detailBackButton.value
function requestRecordDelete(session) {
  deleteError.value = ''
  recordNotice.value = ''
  pendingDelete.value = session
}
const recordError = ref('')
const recordNotice = ref('')
let recordNoticeTimer
onUnmounted(() => clearTimeout(recordNoticeTimer))
const celebrate = ref(false)
let lastCelebrationDay = ''
try {
  lastCelebrationDay = storage.getItem('algoflow:celebration-day') ?? ''
} catch {}
function celebrateDailyCompletion() {
  const today = localDate()
  if (!dailyProblem.value || !isTodayCompleted(dailyProblem.value) || lastCelebrationDay === today) return
  lastCelebrationDay = today
  try {
    storage.setItem('algoflow:celebration-day', today)
  } catch {}
  celebrate.value = true
}
watch(
  () => [dailyProblem.value?.id, isTodayCompleted(dailyProblem.value), date.value],
  celebrateDailyCompletion,
  { immediate: true },
)
function savePractice(form) {
  try {
    refreshDay()
    const next = editingSession.value
      ? editSession(state.value, editingSession.value.id, form)
      : appendSession(
          state.value,
          detail.value.problem.id,
          form,
          crypto.randomUUID(),
          new Date().toISOString(),
        )
    const error = saveState(storage, next)
    if (error) {
      recordError.value = error
      return
    }
    state.value = next
    formDirty.value = false
    closeRecording()
    recordError.value = ''
    recordNotice.value = '已保存，可在「记录」中查看。'
    celebrateDailyCompletion()
  } catch (error) {
    recordError.value = error.message
  }
}
const detailSessions = computed(() =>
  (state.value.sessions ?? [])
    .filter((s) => s.problemId === detail.value?.problem.id)
    .slice()
    .reverse(),
)
function removeRecord() {
  if (!pendingDelete.value || deletingRecord.value) return
  deletingRecord.value = true
  deleteError.value = ''
  try {
    if (!(state.value.sessions ?? []).some((s) => s.id === pendingDelete.value.id))
      throw new Error('这条记录已不存在，请取消后重新查看。')
    const next = deleteSession(state.value, pendingDelete.value.id)
    const error = saveState(storage, next)
    if (error) {
      deleteError.value = '删除失败，记录尚未更改。请检查浏览器存储权限后重试。'
      return
    }
    state.value = next
    pendingDelete.value = null
    viewingSession.value = null
    recordNotice.value = '记录已删除。'
    clearTimeout(recordNoticeTimer)
    recordNoticeTimer = setTimeout(() => {
      if (recordNotice.value === '记录已删除。') recordNotice.value = ''
    }, 3000)
  } catch (error) {
    deleteError.value = error.message || '删除失败，请重试。'
  } finally {
    deletingRecord.value = false
  }
}
const assistanceName = (value) =>
  ({ INDEPENDENT: '独立完成 / 尝试', HINT: '查看提示', SOLUTION: '参考题解' })[value] ?? value
const clearingData = ref(false)
const clearError = ref('')
function confirmClearData() {
  try {
    clearAppData(window.localStorage)
    window.history.replaceState(null, '', '#/profile')
    window.location.reload()
  } catch (error) {
    clearError.value = error.message
  }
}
const importNotice = ref('')
function confirmBackupImport(backup) {
  const plan = planImport(state.value, backup)
  const error = saveState(storage, plan.next)
  if (error) {
    importNotice.value = error
    return
  }
  state.value = plan.next
  importNotice.value = `导入完成：新增 ${plan.added} 条，重复跳过 ${plan.duplicates} 条，冲突保留本地 ${plan.conflicts.length} 条。`
}
function exportArchive() {
  const data = {
    schemaVersion: 1,
    exportedAt: new Date().toISOString(),
    learning: state.value,
    trainingChoice: training.value,
  }
  const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }))
  const a = document.createElement('a')
  a.href = url
  a.download = `AlgoFlow-${localDate()}.json`
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
const todayOverview = computed(() => learningStatistics(state.value.sessions ?? [], date.value))
const detail = ref(null)
const topicStatsOpen = ref(false)
const summaryOpen = ref(false)
const chatPage = ref(null)
const chatContext = ref({ page: 'coach' })
function askCoach(question = '') {
  const problem =
    detail.value?.problem ??
    (activeTab.value === 'today'
      ? dailyProblem.value
      : activeTab.value === 'practice' && !browsingLibrary.value
        ? randomProblem.value
        : null)
  const context = {
    page: location.hash.slice(2).split('?')[0] || activeTab.value,
    problemId: problem?.id,
    title: problem?.title,
  }
  if (!navigate('#/coach', { context })) return
  if (question) nextTick(() => chatPage.value.send(question))
}
const activeTab = ref('today')
const formDirty = ref(false)
const routeBase = () => `#/${activeTab.value}`
function routeFor(view = 'root', session = null) {
  const params = new URLSearchParams()
  if (detail.value) {
    params.set('problem', detail.value.problem.id)
    params.set('source', detail.value.source)
    params.set('reason', detail.value.explanation)
  }
  if (session) params.set('session', session.id)
  return view === 'root' ? routeBase() : `${routeBase()}/${view}?${params}`
}
function rememberUI() {
  window.history.replaceState(
    {
      ...window.history.state,
      ui: {
        libraryView: libraryView.value ? JSON.parse(JSON.stringify(libraryView.value)) : null,
        randomTopic: randomTopic.value,
        randomDifficulty: randomDifficulty.value,
        randomId: randomProblem.value?.id,
        randomAttempted: randomAttempted.value,
        randomResultFilters: randomResultFilters.value ? { ...randomResultFilters.value } : null,
        scroll: window.scrollY,
      },
    },
    '',
    window.location.href,
  )
}
let restoringUI = false
function restoreUI() {
  const ui = window.history.state?.ui
  if (!ui) return
  restoringUI = true
  libraryView.value = ui.libraryView ?? null
  const restored = restoreRandomSnapshot(ui, state.value.completedIds)
  randomTopic.value = restored.topicId
  randomDifficulty.value = restored.difficulty
  randomProblem.value = restored.problem
  randomAttempted.value = restored.attempted
  randomResultFilters.value = restored.resultFilters
  randomRestoreMessage.value = restored.message
  restoringUI = false
}
let acceptedUrl = window.location.hash
let acceptedState = window.history.state
function applyRoute() {
  refreshDay()
  if (/^#\/profile\/coach\/?(?:\?|$)/.test(location.hash)) {
    history.replaceState(history.state, '', '#/coach')
  }
  const [path, query = ''] = window.location.hash.replace(/^#\/?/, '').split('?')
  const [tab, view] = path.split('/')
  activeTab.value = ['today', 'practice', 'coach', 'review', 'profile'].includes(tab) ? tab : 'today'
  browsingLibrary.value = activeTab.value === 'practice' && view === 'library'
  topicStatsOpen.value = activeTab.value === 'profile' && view === 'topics'
  summaryOpen.value = tab === 'coach' && !!history.state?.summary
  if (tab === 'coach') chatContext.value = history.state?.coachContext ?? { page: 'coach' }
  const enteringSettings = activeTab.value === 'today' && view === 'settings'
  if (enteringSettings && !trainingSettingsOpen.value) trainingMessage.value = ''
  trainingSettingsOpen.value = enteringSettings
  panel.value = activeTab.value === 'practice' ? 'random' : ''
  const params = new URLSearchParams(query)
  const problem = problems.find((p) => p.id === params.get('problem'))
  detail.value =
    problem && ['problem', 'record'].includes(view)
      ? {
          problem,
          source: params.get('source') || 'daily',
          explanation: params.get('reason') || problem.focus,
        }
      : null
  editingSession.value = (state.value.sessions ?? []).find((s) => s.id === params.get('session')) ?? null
  recording.value = !!detail.value && view === 'record'
  formDirty.value = false
  pendingDelete.value = null
  restoreUI()
  acceptedUrl = window.location.hash
  acceptedState = window.history.state
  nextTick(() => window.scrollTo(0, window.history.state?.ui?.scroll ?? 0))
}
watch(
  () => [
    randomTopic.value,
    randomDifficulty.value,
    randomProblem.value?.id,
    randomAttempted.value,
    JSON.stringify(randomResultFilters.value),
    JSON.stringify(libraryView.value),
  ],
  () => {
    if (!restoringUI) rememberUI()
  },
  { flush: 'sync' },
)
function mayLeave() {
  return !formDirty.value || window.confirm('训练记录尚未保存，确定放弃修改？')
}
function navigate(url, { summary = false, context = chatContext.value } = {}) {
  if (!mayLeave()) return
  rememberUI()
  const ui = window.history.state?.ui
  const entry = { ui, summary }
  if (url.startsWith('#/coach')) {
    entry.ui = { ...ui, scroll: 0 }
    entry.coachContext = { ...context }
  }
  window.history.pushState(entry, '', url)
  applyRoute()
  window.scrollTo(0, 0)
  return true
}
function switchTab(tab) {
  if (tab === 'coach' && activeTab.value !== 'coach') return askCoach()
  if (
    tab !== activeTab.value ||
    browsingLibrary.value ||
    trainingSettingsOpen.value ||
    topicStatsOpen.value ||
    summaryOpen.value
  )
    navigate(`#/${tab}`)
}
function browseLibrary(node) {
  if (node)
    libraryView.value = {
      path: [node.id],
      selectedTopicId: node.children?.length ? '' : node.id,
      showingProblems: !node.children?.length,
    }
  navigate('#/practice/library')
}
function showDetail(problem, source) {
  if (!problem) return
  detail.value = {
    problem,
    source,
    explanation:
      source === 'daily'
        ? trainingReason.value + problem.focus
        : ['profile', 'review', 'library'].includes(source)
          ? problem.focus
          : reason.value,
  }
  recordNotice.value = ''
  recordError.value = ''
  navigate(routeFor('problem'))
}
function openCoachProblem({ problemId, reason: why }) {
  const problem = problems.find((p) => p.id === problemId)
  if (!problem) return
  detail.value = { problem, source: 'coach', explanation: why || problem.focus }
  recordNotice.value = ''
  recordError.value = ''
  navigate(routeFor('problem'), { summary: true })
}
function openRecording(session = null) {
  recordError.value = ''
  navigate(routeFor('record', session))
}
function closeRecording() {
  navigate(routeFor('problem'))
}
function closeDetail() {
  if (detail.value?.source === 'coach') return navigate('#/coach', { summary: true })
  navigate(detail.value?.source === 'library' ? '#/practice/library' : routeBase())
}
function onNavigation() {
  if (!mayLeave()) {
    window.history.pushState(acceptedState, '', acceptedUrl)
    return
  }
  applyRoute()
}
function beforeUnload(event) {
  if (formDirty.value) {
    event.preventDefault()
    event.returnValue = ''
  }
}
onMounted(() => {
  applyRoute()
  window.addEventListener('popstate', onNavigation)
  window.addEventListener('beforeunload', beforeUnload)
})
onUnmounted(() => {
  window.removeEventListener('popstate', onNavigation)
  window.removeEventListener('beforeunload', beforeUnload)
})
refreshDay()
let timer
function onVisible() {
  if (document.visibilityState === 'visible') resumeDay()
}
function onStorage(event) {
  if (event.key === null || ['algoflow:v1:learning', 'algoflow:v1:training-choice'].includes(event.key))
    resumeDay()
}
onMounted(() => {
  timer = window.setInterval(refreshDay, 60000)
  window.addEventListener('focus', resumeDay)
  window.addEventListener('pageshow', resumeDay)
  window.addEventListener('storage', onStorage)
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('focus', resumeDay)
  window.removeEventListener('pageshow', resumeDay)
  window.removeEventListener('storage', onStorage)
  document.removeEventListener('visibilitychange', onVisible)
})
const calendarOpen = ref(false)
watch([activeTab, detail, trainingSettingsOpen], () => {
  calendarOpen.value = false
})
</script>

<template>
  <BottomSheet
    v-if="calendarOpen"
    title="训练日历"
    description="回顾每一天的学习积累"
    @close="calendarOpen = false"
  >
    <TrainingCalendar :sessions="state.sessions ?? []" :today="date" />
  </BottomSheet>
  <ConfirmDialog
    v-if="pendingDelete"
    title="删除训练记录？"
    description="删除后无法恢复，确定要删除这条记录吗？"
    confirm-label="删除"
    danger
    :error="deleteError"
    :busy="deletingRecord"
    :fallback-focus="deleteFocusFallback"
    @cancel="pendingDelete = null"
    @confirm="removeRecord"
  />
  <ClearDataDialog
    v-if="clearingData"
    :error="clearError"
    @cancel="clearingData = false"
    @confirm="confirmClearData"
  />
  <CompletionCelebration v-if="celebrate" @close="celebrate = false" />
  <AppShell :active="activeTab" :secondary="!!detail" @navigate="switchTab">
    <div class="page-shell">
      <CoachButton v-if="activeTab !== 'coach' || detail" @click="askCoach()" />
      <button
        v-if="!detail && activeTab !== 'coach' && (activeTab !== 'today' || trainingSettingsOpen)"
        class="calendar-trigger"
        aria-label="查看训练日历"
        @click="calendarOpen = true"
      >
        <svg viewBox="0 0 24 24"><path d="M4 5h16v16H4zM4 10h16M8 3v4m8-4v4" /></svg>
      </button>
      <main v-if="recording && detail" class="detail-page">
        <button class="back-button" @click="closeRecording">‹ 返回题目详情</button>
        <div class="tags">
          <span>{{ detail.problem.platform }} {{ detail.problem.externalId }}</span
          ><span>{{ detail.problem.title }}</span>
        </div>
        <PracticeForm
          :session="editingSession"
          :error="recordError"
          @dirty="formDirty = $event"
          @save="savePractice"
          @cancel="closeRecording"
        />
      </main>
      <main v-if="detail" v-show="!recording" class="detail-page">
        <button ref="detailBackButton" class="back-button" @click="closeDetail">
          ‹ 返回{{
            detail.source === 'library'
              ? '题库'
              : detail.source === 'coach'
                ? 'AI 教练'
                : { today: '今日', practice: '刷题', review: '记录', profile: '我的' }[activeTab]
          }}
        </button>
        <article class="preview">
          <p class="problem-id">
            {{ detail.problem.id }} ·
            {{
              detail.source === 'library'
                ? '题库选题'
                : detail.source === 'coach'
                  ? 'AI 教练推荐'
                  : detail.source === 'daily'
                    ? '每日推荐'
                    : ['review', 'profile'].includes(detail.source)
                      ? '训练档案'
                      : '随机刷题'
            }}
          </p>
          <h1 id="detail-title" tabindex="-1">{{ detail.problem.title }}</h1>
          <div class="tags">
            <span>来源：{{ detail.problem.platform }}</span>
            <span class="difficulty-badge" :data-level="detail.problem.difficulty"
              >{{ detail.problem.difficulty }} · 自定分级</span
            >
            <span v-for="id in detail.problem.leafTopicIds" :key="id">{{ topicPath(id) }}</span>
          </div>
          <span
            v-if="detailSessions[0]"
            class="verdict"
            :class="{ passed: detailSessions[0].verdict === 'AC', wrong: detailSessions[0].verdict === 'WA' }"
            >{{ detailSessions[0].verdict === 'UNFINISHED' ? '未完成' : detailSessions[0].verdict }} ·
            {{ assistanceName(detailSessions[0].assistanceLevel) }}</span
          >
          <h3>推荐理由</h3>
          <p>{{ detail.explanation }}</p>
        </article>
        <section class="preview">
          <h3>卡住了？问教练</h3>
          <div class="ask-options">
            <button
              v-for="q in ['给个提示别剧透', '讲讲核心思路', '我的错因是什么', '类似题推荐']"
              :key="q"
              @click="askCoach(q)"
            >
              {{ q }}
            </button>
          </div>
        </section>
        <div class="detail-actions">
          <a
            class="secondary-button problem-link"
            :href="detail.problem.url"
            target="_blank"
            rel="noopener noreferrer"
          >
            查看完整题目
          </a>
          <button class="primary-button" @click="openRecording()">
            {{ detailSessions.length ? '重新训练' : '记录本次训练' }}
          </button>
        </div>
        <article class="history">
          <p v-if="recordNotice" class="record-feedback" role="status">{{ recordNotice }}</p>
          <section v-if="detailSessions.length">
            <h2>训练历史 · {{ detailSessions.length }} 次</h2>
            <article v-for="session in detailSessions" :key="session.id" class="history-record">
              <span
                class="verdict"
                :class="{
                  passed: session.verdict === 'AC',
                  wrong: session.verdict === 'WA',
                  timeout: session.verdict === 'TLE',
                }"
                >{{ session.verdict === 'UNFINISHED' ? '未完成' : session.verdict }}</span
              >
              <p>
                {{ new Date(session.recordedAt).toLocaleString('zh-CN') }} · 手动自报 · 掌握
                {{ session.masteryPercent ?? session.selfRating * 20 }}%
              </p>
              <div class="record-actions">
                <button @click="viewingSession = viewingSession?.id === session.id ? null : session">
                  {{ viewingSession?.id === session.id ? '收起' : '查看' }}
                </button>
                <button @click="openRecording(session)">编辑</button>
                <button @click="requestRecordDelete(session)">删除</button>
              </div>
              <div v-if="viewingSession?.id === session.id">
                <p>完成方式：{{ assistanceName(session.assistanceLevel) }}</p>
                <p>
                  耗时：{{
                    session.durationSeconds == null ? '未填写' : session.durationSeconds / 60 + ' 分钟'
                  }}
                </p>
                <p>错因：{{ session.errorTypes?.join('、') || '未填写' }}</p>
                <p class="record-note">笔记：{{ session.note || '未填写' }}</p>
                <button @click="askCoach('我的错因是什么')">问教练 ›</button>
              </div>
            </article>
          </section>
          <p v-if="['review', 'profile'].includes(detail.source)">
            已完成以最近一次训练结果为准：AC
            计为完成；其他结果重新进入未完成候选。尚无训练记录的题目保留旧版手动标记。
          </p>
        </article>
      </main>
      <main v-show="!detail">
        <TodayPage v-show="activeTab === 'today' && !trainingSettingsOpen">
          <StudyActivity :activity="activity" :date="todayLabel" @calendar="calendarOpen = true" />
          <p v-if="warning" class="notice" role="alert">{{ warning }}</p>
          <section
            class="daily-card today-result clickable-card"
            aria-labelledby="daily-title"
            :tabindex="dailyProblem ? 0 : undefined"
            :role="dailyProblem ? 'link' : undefined"
            @click="showDetail(dailyProblem, 'daily', $event)"
            @keydown.enter.self.prevent="showDetail(dailyProblem, 'daily', $event)"
          >
            <template v-if="dailyProblem">
              <p class="eyebrow">今日推荐 · {{ topicName(dailyProblem.topicIds[0]) }}</p>
              <h2 id="daily-title">{{ dailyProblem.title }}</h2>
              <div class="tags">
                <span class="difficulty-badge" :data-level="dailyProblem.difficulty">{{
                  dailyProblem.difficulty
                }}</span>
                <span>{{ dailyProblem.platform }} {{ dailyProblem.externalId }}</span>
                <span v-if="isTodayCompleted(dailyProblem)" class="passed">✓ 已完成</span>
              </div>
              <button class="primary-button" @click.stop="showDetail(dailyProblem, 'daily')">
                {{ isTodayCompleted(dailyProblem) ? '回顾今日训练' : '开始今日训练' }}
              </button>
              <button class="ask-link" @click.stop="askCoach('这题该怎么入手？')">
                <Bolt />问教练：这题该怎么入手？
              </button>
            </template>
            <template v-else>
              <h2 id="daily-title">当前没有可推荐的新题</h2>
              <p class="daily-description">
                当前训练范围内没有未完成题目。已保留你的专题设置，请切换专题或难度，或前往刷题页练习。
              </p>
            </template>
          </section>
          <div class="overview-grid">
            <article>
              <b>{{ todayOverview.practiced }}</b
              ><small>已练题目</small>
            </article>
            <article>
              <b class="success">{{ todayOverview.independent }}</b
              ><small>独立 AC</small>
            </article>
          </div>
          <div class="list-group training-settings-group">
            <button class="list-row training-settings-entry" @click="navigate('#/today/settings')">
              <span class="list-icon">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0" />
                  <circle cx="16" cy="6" r="2" />
                  <circle cx="10" cy="12" r="2" />
                  <circle cx="18" cy="18" r="2" />
                </svg>
              </span>
              <span class="list-copy">
                调整学习专题与难度
                <small>
                  {{ training?.confirmed ? '按长期设置推荐 · 刷新保留' : '随机推荐 · 刷新保留今日题目' }}
                </small>
              </span>
              <span class="list-chevron" aria-hidden="true">›</span>
            </button>
          </div>
        </TodayPage>
        <TrainingSettingsPage
          v-if="activeTab === 'today' && trainingSettingsOpen"
          v-model:settings="draftSettings"
          :message="trainingMessage"
          @back="navigate('#/today')"
          @confirm="confirmTraining() && navigate('#/today')"
        />
        <PracticePage
          @browse-library="browseLibrary"
          v-show="activeTab === 'practice' && !browsingLibrary"
          :topic="randomTopic"
          :difficulty="randomDifficulty"
          :problem="randomProblem"
          :attempted="randomAttempted"
          :message="randomRestoreMessage"
          @update:topic="
            (value) => {
              randomTopic = value
              resetRandomResult()
            }
          "
          @update:difficulty="
            (value) => {
              randomDifficulty = value
              resetRandomResult()
            }
          "
          @draw="randomDraw"
          @open="(problem) => showDetail(problem, 'random')"
        />
        <section v-show="activeTab === 'practice' && browsingLibrary" class="library-page">
          <button class="library-return" @click="navigate('#/practice')">‹ 返回刷题</button>
          <ProblemLibrary
            v-model:view="libraryView"
            :completed-ids="state.completedIds"
            @open="(problem) => showDetail(problem, 'library')"
          />
        </section>
        <ReviewPage
          v-show="activeTab === 'review'"
          :sessions="state.sessions ?? []"
          @open="(problem) => showDetail(problem, 'review')"
        />
        <section v-if="topicStatsOpen" class="topic-stats-page">
          <button class="library-return" @click="navigate('#/profile')">‹ 返回我的</button>
          <header class="page-header">
            <h1>学习统计</h1>
            <p class="page-subtitle">按题库计算各专题已练覆盖率</p>
          </header>
          <LearningStatistics all-topics :sessions="state.sessions ?? []" :today="date" />
        </section>
        <CoachChat
          ref="chatPage"
          v-show="activeTab === 'coach' && !summaryOpen"
          :active="activeTab === 'coach' && !summaryOpen && !detail"
          :state="state"
          :context="chatContext"
          @summary="navigate('#/coach', { summary: true })"
        />
        <CoachPage
          v-if="summaryOpen"
          :state="state"
          @back="navigate('#/coach')"
          @open-problem="openCoachProblem"
        />
        <ProfilePage v-show="activeTab === 'profile' && !topicStatsOpen && !summaryOpen">
          <header class="page-header"><h1>我的</h1></header>
          <div class="identity">
            <span class="avatar"><Bolt /></span>
            <div>
              <h2>AlgoFlow</h2>
              <small>连续打卡 {{ activity.streak }} 天 · 累计训练 {{ todayOverview.total }} 次</small>
            </div>
          </div>
          <LearningStatistics
            :sessions="state.sessions ?? []"
            :today="date"
            :current-topic="training?.confirmed ? training.topicId : undefined"
            @view-all="navigate('#/profile/topics')"
            @settings="navigate('#/today/settings')"
          />
          <div class="section-title"><h2>训练</h2></div>
          <section class="more-section list-group">
            <button class="list-row" @click="switchTab('review')">
              <span class="list-icon green">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M8 4H5v17h14V4h-3M9 2h6v4H9zM8 11h8M8 15h5" />
                </svg>
              </span>
              <span class="list-copy">
                查看训练档案
                <small>每题最近一次训练与复习状态</small>
              </span>
              <span class="list-chevron" aria-hidden="true">›</span>
            </button>
            <button class="list-row coach-entry" @click="switchTab('coach')">
              <span class="list-icon">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path
                    d="M12 3l1.8 4.7L18.5 9.5l-4.7 1.8L12 16l-1.8-4.7L5.5 9.5l4.7-1.8L12 3ZM18 15l.9 2.1L21 18l-2.1.9L18 21l-.9-2.1L15 18l2.1-.9L18 15Z"
                  />
                </svg>
              </span>
              <span class="list-copy">
                AI 教练
                <small>薄弱点分析 · 推荐题 · 7 天计划</small>
              </span>
              <span class="list-chevron" aria-hidden="true">›</span>
            </button>
            <button class="list-row" @click="navigate('#/profile/topics')">
              <span class="list-icon orange">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />
                </svg>
              </span>
              <span class="list-copy">
                专题训练统计
                <small>各专题题库覆盖率</small>
              </span>
              <span class="list-chevron" aria-hidden="true">›</span>
            </button>
            <button class="list-row" @click="navigate('#/today/settings')">
              <span class="list-icon blue">
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0" />
                  <circle cx="16" cy="6" r="2" />
                  <circle cx="10" cy="12" r="2" />
                  <circle cx="18" cy="18" r="2" />
                </svg>
              </span>
              <span class="list-copy">
                训练设置
                <small>学习专题与难度</small>
              </span>
              <span class="list-chevron" aria-hidden="true">›</span>
            </button>
          </section>
          <div class="section-title">
            <h2>数据管理</h2>
            <span>仅保存在本机浏览器</span>
          </div>
          <article class="preview data-card">
            <button class="secondary-button" @click="exportArchive">导出训练档案 JSON</button>
            <BackupImport :state="state" @confirm="confirmBackupImport" />
            <button
              class="danger-button clear-data-entry"
              @click="clearError = ''; clearingData = true"
            >
              清空全部数据
            </button>
            <p v-if="importNotice" role="status">{{ importNotice }}</p>
            <p class="data-footnote">
              数据只保存在当前浏览器和当前地址，可通过 JSON 备份手动迁移。手动结果不代表 OJ 官方判题。
            </p>
          </article>
        </ProfilePage>
      </main>
    </div>
  </AppShell>
</template>
