<script setup>
import CategoryGrid from '../components/CategoryGrid.vue'
import { computed } from 'vue'
import { topicName, topics, topicGroups, difficulties } from '../data/problems.js'
const props = defineProps({
  topic: String,
  difficulty: String,
  problem: Object,
  attempted: Boolean,
  message: String,
})
const emit = defineEmits(['update:topic', 'update:difficulty', 'draw', 'open', 'browse-library'])
const quickTopics = [{ id: '', name: '全部' }, ...topicGroups]
const isSelected = (id) =>
  topic.value === id || !!topics.find((t) => t.id === props.topic)?.ancestorIds.includes(id)
const topic = computed(() => props.topic)
const topicLevels = computed(() => {
  const levels = []
  let node = topicGroups.find(
    (n) => n.id === props.topic || topics.find((t) => t.id === props.topic)?.ancestorIds.includes(n.id),
  )
  while (node?.children?.length) {
    levels.push({ id: node.id, name: node.name, children: node.children })
    node = node.children.find(
      (n) => n.id === props.topic || topics.find((t) => t.id === props.topic)?.ancestorIds.includes(n.id),
    )
  }
  return levels
})
const conditions = computed(
  () => `${props.topic ? topicName(props.topic) : '全部专题'} · ${props.difficulty || '全部难度'}`,
)
</script>

<template>
  <section class="training-page" aria-labelledby="training-title">
    <header class="training-heading"><h1 id="training-title">随机练习</h1></header>
    <div class="training-controls">
      <h2>学习专题</h2>
      <div class="topic-chips" role="group" aria-label="专题筛选">
        <button
          v-for="item in quickTopics"
          :key="item.id"
          :aria-pressed="isSelected(item.id)"
          :class="{ selected: isSelected(item.id) }"
          @click="emit('update:topic', item.id)"
        >
          {{ item.name }}
        </button>
      </div>
      <div v-for="level in topicLevels" :key="level.id" class="subtopic-level">
        <span class="subtopic-label">{{ level.name }}</span>
        <div class="topic-chips" role="group" :aria-label="level.name + '子专题'">
          <button
            :aria-pressed="topic === level.id"
            :class="{ selected: topic === level.id }"
            @click="emit('update:topic', level.id)"
          >
            全部{{ level.name }}
          </button>
          <button
            v-for="child in level.children"
            :key="child.id"
            :aria-pressed="isSelected(child.id)"
            :class="{ selected: isSelected(child.id) }"
            @click="emit('update:topic', child.id)"
          >
            {{ child.name }}
          </button>
        </div>
      </div>
      <h2>练习难度</h2>
      <div class="difficulty-segment" role="group" aria-label="难度筛选">
        <button
          v-for="value in ['', ...difficulties]"
          :key="value"
          :aria-pressed="difficulty === value"
          :class="{ selected: difficulty === value }"
          @click="emit('update:difficulty', value)"
        >
          {{ value || '全部' }}
        </button>
      </div>
      <small>{{ conditions }} · 已排除完成题目</small>
      <button class="draw-button" @click="emit('draw')">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M3 6h3c5 0 6 12 11 12h4m-4-4 4 4-4 4M3 18h3c2 0 3-2 4-4m4-4c1-2 2-4 4-4h3m-4-4 4 4-4 4" />
        </svg>
        随机抽取一道题
      </button>
    </div>
    <p v-if="message" class="training-notice" role="status">{{ message }}</p>
    <template v-if="problem">
      <div class="result-heading">
        <h2>本次抽取结果</h2>
        <span>按当前条件随机抽取</span>
      </div>
      <article
        class="draw-result"
        aria-labelledby="draw-result-title"
        role="link"
        tabindex="0"
        @click="emit('open', problem)"
        @keydown.enter.self.prevent="emit('open', problem)"
      >
        <div class="result-meta">
          <span>
            {{ problem.platform }}
            <small>{{ problem.externalId }}</small>
          </span>
          <span class="difficulty-badge" :data-level="problem.difficulty">{{ problem.difficulty }}</span>
        </div>
        <h3 id="draw-result-title">{{ problem.title }}</h3>
        <p class="problem-focus">{{ problem.focus }}</p>
        <div class="result-tags">
          <span v-for="id in problem.leafTopicIds" :key="id">{{ topicName(id) }}</span>
        </div>
        <div class="result-status">
          <span>按专题与难度筛选</span>
          <span>未完成</span>
        </div>
        <button class="details-button" @click.stop="emit('open', problem)">查看题目详情</button>
        <button class="redraw-button" @click.stop="emit('draw')">
          <span aria-hidden="true">⟳</span>
          重新抽题
        </button>
      </article>
    </template>
    <section
      v-else-if="attempted"
      class="training-empty"
      :class="{ 'no-candidates': attempted }"
      aria-labelledby="training-empty-title"
      :role="attempted && !message ? 'status' : undefined"
    >
      <div class="empty-orbit" aria-hidden="true">
        <svg viewBox="0 0 32 32">
          <path
            d="m13 6 2.5 8.5L24 17l-8.5 2.5L13 28l-2.5-8.5L2 17l8.5-2.5L13 6Zm12-3 1.5 4.5L31 9l-4.5 1.5L25 15l-1.5-4.5L19 9l4.5-1.5L25 3Z"
          />
        </svg>
      </div>
      <h2 id="training-empty-title">当前没有符合条件的题目</h2>
      <p>请更换专题或难度，再重新抽题。</p>
      <span class="current-conditions">当前条件：{{ conditions }}</span>
    </section>

    <div class="section-title">
      <h2>专题题库</h2>
      <button @click="emit('browse-library')">浏览全部 ›</button>
    </div>
    <CategoryGrid @enter="(node) => emit('browse-library', node)" />
  </section>
</template>
