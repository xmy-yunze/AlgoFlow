<script setup>
import { computed, ref, nextTick } from 'vue'
import BottomSheet from '../components/BottomSheet.vue'
import { topicGroups, topics, topicPath, difficulties } from '../data/problems.js'
import topicIcon from '../assets/categories/basic.svg'
import chevron from '../assets/categories/chevron.svg'
import bookmark from '../assets/categories/bookmark.svg'
const props = defineProps({ settings: { type: Object, required: true }, message: String })
const emit = defineEmits(['update:settings', 'confirm', 'back'])
const sheet = ref(''), path = ref([]), options = ref(null)
const level = computed(() => { let node = null, nodes = topicGroups; for (const id of path.value) { node = nodes.find(n => n.id === id); nodes = node?.children ?? [] } return { node, nodes } })
const selectedTopic = computed(() => topics.find(t => t.id === props.settings.topicId))
const difficultyNotes = { 基础: '巩固基本概念与常见题型', 进阶: '练习方法组合与思路拓展', 挑战: '尝试更有挑战的算法问题' }
function openTopic() { path.value = []; sheet.value = 'topic' }
function chooseTopic(id) { emit('update:settings', { ...props.settings, topicId: id }); sheet.value = '' }
function chooseDifficulty(difficulty) { emit('update:settings', { ...props.settings, difficulty }); sheet.value = '' }
function focusOptions() { nextTick(() => options.value?.querySelector('button')?.focus()) }
function enter(node) { if (node.children?.length) { path.value.push(node.id); focusOptions() } else chooseTopic(node.id) }
function backLevel() { path.value.pop(); focusOptions() }
</script>

<template>
  <section class="training-settings-view" aria-labelledby="training-settings-title">
    <button class="settings-back" @click="emit('back')">
      <svg viewBox="0 0 20 20" aria-hidden="true"><path d="m12 4-6 6 6 6" /></svg>
      返回今日
    </button>
    <header class="settings-heading">
      <h1 id="training-settings-title">训练设置</h1>
      <p>选好方向，让每天的练习更有积累。</p>
    </header>
    <p class="group-caption">每日训练</p>
    <div class="settings-group">
      <button
        class="setting-row"
        aria-label="学习专题"
        aria-haspopup="dialog"
        :aria-expanded="sheet === 'topic'"
        @click="openTopic"
      >
        <span class="setting-icon topic-icon"><img :src="topicIcon" alt="" /></span>
        <span class="setting-copy">
          <strong>学习专题</strong>
          <span>{{ topicPath(settings.topicId) }}</span>
        </span>
        <img class="row-chevron" :src="chevron" alt="" />
      </button>
      <button
        class="setting-row"
        aria-label="学习难度"
        aria-haspopup="dialog"
        :aria-expanded="sheet === 'difficulty'"
        @click="sheet = 'difficulty'"
      >
        <span class="setting-icon difficulty-icon">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 17v3M12 11v9M19 4v16" /></svg>
        </span>
        <span class="setting-copy">
          <strong>学习难度</strong>
          <span>{{ settings.difficulty }}</span>
        </span>
        <img class="row-chevron" :src="chevron" alt="" />
      </button>
    </div>
    <p class="group-footnote">点选设置项进行调整，确认后才会生效。</p>
    <div class="settings-policy">
      <img :src="bookmark" alt="" />
      <p>
        每天按确认的专题与难度推荐，
        <br />
        直到你主动切换。
      </p>
    </div>
    <button class="confirm-training" @click="emit('confirm')">确认训练</button>
    <p v-if="message" class="settings-message" role="status">{{ message }}</p>
    <p class="confirm-footnote">确认后更新今日推荐，并保存为长期训练设置。</p>
    <BottomSheet
      v-if="sheet"
      :title="sheet === 'topic' ? '选择学习专题' : '选择学习难度'"
      @close="sheet = ''"
    >
      <template v-if="sheet === 'topic'">
        <div class="topic-level-heading">
          <button v-if="path.length" class="sheet-back" @click="backLevel">
            <span aria-hidden="true">‹</span>
            上一级
          </button>
          <span>{{ level.node?.name ?? '全部大类' }}</span>
        </div>
        <button v-if="level.node" class="whole-topic" @click="chooseTopic(level.node.id)">
          <span>选择整个「{{ level.node.name }}」</span>
          <span v-if="settings.topicId === level.node.id" class="selection-check" aria-hidden="true">✓</span>
        </button>
        <div ref="options" class="sheet-options">
          <button
            v-for="node in level.nodes"
            :key="node.id"
            class="sheet-option"
            :class="{ chosen: settings.topicId === node.id }"
            @click="enter(node)"
          >
            <span>{{ node.name }}</span>
            <span v-if="settings.topicId === node.id" class="selection-check" aria-hidden="true">✓</span>
            <img v-else-if="node.children?.length" :src="chevron" alt="" />
            <span
              v-else-if="selectedTopic?.ancestorIds.includes(node.id)"
              class="selection-check"
              aria-hidden="true"
            >
              •
            </span>
          </button>
        </div>
      </template>
      <div v-else class="sheet-options difficulty-options">
        <button
          v-for="difficulty in difficulties"
          :key="difficulty"
          class="sheet-option"
          :class="{ chosen: settings.difficulty === difficulty }"
          :aria-pressed="settings.difficulty === difficulty"
          @click="chooseDifficulty(difficulty)"
        >
          <span class="difficulty-copy">
            <strong>{{ difficulty }}</strong>
            <small>{{ difficultyNotes[difficulty] }}</small>
          </span>
          <span v-if="settings.difficulty === difficulty" class="selection-check" aria-hidden="true">✓</span>
        </button>
        <p class="grading-note">难度为 AlgoFlow 题库自定分级。</p>
      </div>
    </BottomSheet>
  </section>
</template>
