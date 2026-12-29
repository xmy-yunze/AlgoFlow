<script setup>
import { computed, ref } from 'vue'
import { problems, topicName } from '../data/problems.js'
import { trainingLog } from '../lib/trainingLog.js'
const props = defineProps({ sessions: { type: Array, default: () => [] } })
defineEmits(['open'])
const filter = ref('all')
const filters = [
  { id: 'all', name: '全部' },
  { id: 'passed', name: '已通过' },
  { id: 'pending', name: '待解决' },
  { id: 'review', name: '待复习' },
]
const rows = computed(() => trainingLog(props.sessions))
const visible = computed(() =>
  rows.value.filter(
    (r) =>
      filter.value === 'all' ||
      (filter.value === 'passed' && r.passed) ||
      (filter.value === 'pending' && !r.passed) ||
      (filter.value === 'review' && r.review),
  ),
)
const problemFor = (id) => problems.find((p) => p.id === id)
const assistance = (value) =>
  ({ INDEPENDENT: '独立完成 / 尝试', HINT: '提示后完成 / 尝试', SOLUTION: '参考题解后完成 / 尝试' })[value] ??
  '未记录'
</script>

<template>
  <section class="training-log">
    <header class="page-header"><h1>训练记录</h1></header>
    <div class="log-stats">
      <div>
        <strong>{{ rows.length }}</strong>
        <span>已练题目</span>
      </div>
      <div>
        <strong>{{ rows.filter((r) => r.passed).length }}</strong>
        <span>已通过</span>
      </div>
      <div>
        <strong>{{ rows.filter((r) => !r.passed || r.review).length }}</strong>
        <span>待巩固</span>
      </div>
    </div>
    <div class="log-filters" role="group" aria-label="训练记录筛选">
      <button
        v-for="item in filters"
        :key="item.id"
        :aria-pressed="filter === item.id"
        :class="{ selected: filter === item.id }"
        @click="filter = item.id"
      >
        {{ item.name }}
      </button>
    </div>
    <div class="log-list">
      <button
        v-for="row in visible"
        :key="row.problemId"
        class="log-item"
        @click="$emit('open', problemFor(row.problemId))"
      >
        <div class="log-item-heading">
          <strong>{{ problemFor(row.problemId)?.title ?? row.problemId }}</strong>
          <span
            class="verdict"
            :class="{
              passed: row.latest.verdict === 'AC',
              wrong: row.latest.verdict === 'WA',
              timeout: row.latest.verdict === 'TLE',
            }"
          >
            {{ row.latest.verdict === 'UNFINISHED' ? '未完成' : row.latest.verdict }}
          </span>
        </div>
        <p>{{ problemFor(row.problemId)?.leafTopicIds.map(topicName).join(' / ') || '专题未记录' }}</p>
        <p>
          {{ assistance(row.latest.assistanceLevel) }} ·
          {{
            row.latest.durationSeconds == null ? '耗时未填写' : row.latest.durationSeconds / 60 + ' 分钟'
          }}
          · 掌握 {{ row.mastery }}%
        </p>
        <span class="log-action">
          <span aria-hidden="true">›</span>
        </span>
      </button>
    </div>
    <p v-if="!visible.length" class="log-empty">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M8 4H5V21H19V4H16M9 2H15V6H9ZM8 11H16M8 15H13" />
      </svg>
      {{
        rows.length
          ? '当前筛选下没有训练题目，可切换其他分类。'
          : '还没有训练记录。完成练习后，在题目详情中记录一次训练。'
      }}
    </p>
    <p class="log-footnote">
      按最近一次训练归类，每题只显示一次。待复习：已通过但掌握不足
      80%，或借助提示、题解完成。所有结果均为手动自报。
    </p>
  </section>
</template>
