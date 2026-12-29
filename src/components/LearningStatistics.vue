<script setup>
import Ring from './Ring.vue'
import { computed } from 'vue'
import { localDate } from '../lib/recommendations.js'
import { problems, topicPath } from '../data/problems.js'
import { learningStatistics } from '../lib/statistics.js'
const props = defineProps({
  allTopics: Boolean,
  currentTopic: String,
  sessions: { type: Array, default: () => [] },
  today: { type: String, default: () => localDate() },
})
const stats = computed(() => learningStatistics(props.sessions, props.today))
const emit = defineEmits(['view-all', 'settings'])
const current = computed(() => {
  if (!props.currentTopic) return null
  const bank = problems.filter((p) => p.topicIds.includes(props.currentTopic))
  const practiced = new Set(props.sessions.map((s) => s.problemId))
  const independent = new Set(
    props.sessions
      .filter((s) => s.verdict === 'AC' && s.assistanceLevel === 'INDEPENDENT')
      .map((s) => s.problemId),
  )
  return {
    name: topicPath(props.currentTopic),
    total: bank.length,
    practiced: bank.filter((p) => practiced.has(p.id)).length,
    independent: bank.filter((p) => independent.has(p.id)).length,
  }
})
</script>

<template>
  <section class="learning-stats">
    <article class="topic-summary">
      <header v-if="!allTopics" class="section-title">
        <h3>专题训练进度</h3>
        <button @click="emit('view-all')">查看全部 ›</button>
      </header>
      <div class="coverage">
        <Ring :value="current?.practiced ?? stats.practiced" :total="current?.total ?? problems.length" />
        <div>
          <small>{{ current?.name || '题库总覆盖率' }}</small>
          <b
            >{{ current?.practiced ?? stats.practiced }}
            <small>/ {{ current?.total ?? problems.length }} 题</small></b
          >
          <span class="success">独立 AC {{ current?.independent ?? stats.independent }} 题</span>
          <div v-if="allTopics" class="ratio" aria-label="已练题中独立 AC 占比">
            <i :style="{ width: (100 * stats.independent) / (stats.practiced || 1) + '%' }" />
          </div>
        </div>
      </div>
      <button v-if="!allTopics && !current" class="settings-link" @click="emit('settings')">
        设置长期训练专题 ›
      </button>
    </article>
    <template v-if="allTopics">
      <small
        >圆环为覆盖率，绿条为已练题中独立 AC
        的占比。同题可属于多个专题，数据不可相加。覆盖率不代表掌握度。</small
      >
      <article v-for="topic in stats.topics" :key="topic.id" class="topic-progress">
        <div>
          <h3>{{ topic.name }}</h3>
          <b
            >{{ topic.practiced }} <small>/ {{ topic.total }} 题</small></b
          >
          <small>{{ topic.total ? '已练 · 独立 AC ' + topic.independent + ' 题' : '暂未收录' }}</small>
          <div class="ratio" aria-label="已练题中独立 AC 占比">
            <i :style="{ width: (100 * topic.independent) / (topic.practiced || 1) + '%' }" />
          </div>
        </div>
        <Ring :value="topic.practiced" :total="topic.total" />
      </article>
    </template>
  </section>
</template>
