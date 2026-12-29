<script setup>
import CategoryGrid from './CategoryGrid.vue'
import { computed, ref, watch } from 'vue'
import { problems, topicGroups, topics, topicName, difficulties } from '../data/problems.js'
import { restoreLibraryView } from '../lib/libraryView.js'
import SmoothSelect from './SmoothSelect.vue'
import basicIcon from '../assets/categories/basic.svg'
import structureIcon from '../assets/categories/structure.svg'
import searchIcon from '../assets/categories/search.svg'
import dpIcon from '../assets/categories/dp.svg'
import mathIcon from '../assets/categories/math.svg'
import stringIcon from '../assets/categories/string.svg'
import graphIcon from '../assets/categories/graph.svg'
import greedyIcon from '../assets/categories/greedy.svg'
import binaryIcon from '../assets/categories/binary.svg'
import sortingIcon from '../assets/categories/sorting.svg'
import prefixIcon from '../assets/categories/prefix.svg'
import chevron from '../assets/categories/chevron.svg'
import selectedChevron from '../assets/categories/chevron-selected.svg'
import backIcon from '../assets/categories/back.svg'
const props = defineProps({ completedIds: { type: Array, default: () => [] }, view: Object })
const emit = defineEmits(['open', 'update:view'])
const categoryPath = ref([]),
  selectedTopicId = ref(''),
  showingProblems = ref(false)
const difficulty = ref(''),
  query = ref(''),
  platform = ref(''),
  limit = ref(30)
const categoryMeta = {
  basics: {
    icon: basicIcon,
    color: 'var(--accent-soft)',
    description: '构建解题基本功',
    intro: '从经典方法开始，打好解题基础',
  },
  'data-structures': { icon: structureIcon, color: '#EDF3FF', description: '组织与管理数据' },
  search: { icon: searchIcon, color: '#EDF6F5', description: '探索解空间' },
  dp: { icon: dpIcon, color: 'var(--accent-soft)', description: '拆解状态与转移' },
  math: { icon: mathIcon, color: '#FAF2E9', description: '发现规律与证明' },
  strings: { icon: stringIcon, color: '#EDF3FF', description: '处理文本与匹配' },
  graph: { icon: graphIcon, color: '#EDF6F5', description: '理解连接与路径' },
  greedy: { icon: greedyIcon, color: '#FAEFF3', description: '寻找更优的策略' },
  'binary-search': { icon: binaryIcon, color: 'var(--accent-soft)', description: '在有序空间中高效定位答案' },
  sorting: { icon: sortingIcon, color: 'var(--fill)', description: '理解顺序，掌握常见排序方法' },
  'prefix-sum': { icon: prefixIcon, color: 'var(--fill)', description: '用预处理加速区间计算' },
}
function meta(node) {
  const root = topics.find((t) => t.id === node.id)?.ancestorIds[0]
  return categoryMeta[node.id] ?? { ...categoryMeta[root], description: `浏览${node.name}相关题目` }
}
const hasProblems = (node) => problems.some((p) => p.topicIds.includes(node.id))
const currentCategory = computed(() => {
  let node = null,
    nodes = topicGroups
  for (const id of categoryPath.value) {
    node = nodes.find((n) => n.id === id)
    nodes = node?.children ?? []
  }
  return { node, nodes }
})
const listNodes = computed(() =>
  currentCategory.value.nodes.length
    ? currentCategory.value.nodes
    : currentCategory.value.node
      ? [currentCategory.value.node]
      : [],
)
const topic = computed(() => selectedTopicId.value || currentCategory.value.node?.id || '')
function enterCategory(node) {
  categoryPath.value.push(node.id)
  selectedTopicId.value = node.children?.length ? '' : node.id
  showingProblems.value = !node.children?.length
  query.value = ''
  difficulty.value = ''
  platform.value = ''
}
function selectTopic(node) {
  selectedTopicId.value = node.id
  if (node.children?.length) categoryPath.value.push(node.id)
  showingProblems.value = !node.children?.length
  query.value = ''
}
function categoryBack() {
  if (showingProblems.value) {
    showingProblems.value = false
    if (!currentCategory.value.nodes.length) {
      categoryPath.value.pop()
      selectedTopicId.value = ''
    }
  } else {
    categoryPath.value.pop()
    selectedTopicId.value = ''
  }
  query.value = ''
}
const isSearching = computed(() => !!query.value.trim())
const filtered = computed(() =>
  problems.filter((p) =>
    isSearching.value
      ? `${p.title} ${p.id} ${p.externalId}`.toLowerCase().includes(query.value.trim().toLowerCase())
      : (!topic.value || p.topicIds.includes(topic.value)) &&
        (!difficulty.value || p.difficulty === difficulty.value) &&
        (!platform.value || p.platform === platform.value),
  ),
)
const visible = computed(() => filtered.value.slice(0, limit.value))
const groups = computed(() =>
  topicGroups
    .map((group) => ({
      ...group,
      items: visible.value.filter((p) => topicGroups.find((g) => p.topicIds.includes(g.id))?.id === group.id),
    }))
    .filter((g) => g.items.length),
)
watch([topic, difficulty, query, platform], () => (limit.value = 30))
let restoring = false
watch(
  () => props.view,
  (raw) => {
    restoring = true
    const v = restoreLibraryView(raw)
    categoryPath.value = v.path
    selectedTopicId.value = v.selectedTopicId
    showingProblems.value = v.showingProblems
    difficulty.value = v.difficulty
    platform.value = v.platform
    query.value = v.query
    limit.value = v.limit
    restoring = false
  },
  { immediate: true, deep: true, flush: 'sync' },
)
watch(
  () => ({
    path: [...categoryPath.value],
    selectedTopicId: selectedTopicId.value,
    showingProblems: showingProblems.value,
    difficulty: difficulty.value,
    platform: platform.value,
    query: query.value,
    limit: limit.value,
  }),
  (snapshot) => {
    if (!restoring && JSON.stringify(snapshot) !== JSON.stringify(props.view)) emit('update:view', snapshot)
  },
  { deep: true, flush: 'sync' },
)
</script>

<template>
  <section class="problem-library" aria-labelledby="library-title">
    <button v-if="categoryPath.length" class="category-back" @click="categoryBack">
      <img :src="backIcon" alt="" />
      {{ showingProblems ? '返回专题浏览' : categoryPath.length === 1 ? '题库分类' : '上一级' }}
    </button>
    <header class="library-heading">
      <h1 id="library-title">
        {{
          showingProblems && selectedTopicId
            ? topicName(selectedTopicId)
            : (currentCategory.node?.name ?? '专题题库')
        }}
      </h1>
      <p>
        {{
          currentCategory.node
            ? meta(currentCategory.node).intro || meta(currentCategory.node).description
            : '选择一个方向，开始针对性训练'
        }}
      </p>
    </header>
    <label class="library-search">
      搜索全部题库
      <input
        v-model="query"
        type="search"
        placeholder="搜索全部题目，输入名称或题号"
        maxlength="200"
        enterkeyhint="search"
      />
    </label>
    <p v-if="isSearching" class="library-help" role="status">正在搜索全部题库</p>
    <CategoryGrid v-if="!isSearching && !categoryPath.length" @enter="enterCategory" />
    <template v-else-if="!isSearching && !showingProblems">
      <div class="topic-list">
        <button
          v-for="node in listNodes"
          :key="node.id"
          class="topic-row"
          :class="{ selected: selectedTopicId === node.id }"
          :aria-pressed="selectedTopicId === node.id"
          :disabled="!hasProblems(node)"
          @click="selectTopic(node)"
        >
          <span
            class="category-icon"
            :style="{ background: selectedTopicId === node.id ? 'var(--accent-soft)' : 'var(--fill)' }"
          >
            <img :src="meta(node).icon" alt="" />
          </span>
          <span class="topic-copy">
            <strong>{{ node.name }}</strong>
            <small>{{ hasProblems(node) ? meta(node).description : '暂无可练题目' }}</small>
          </span>
          <img class="entry-arrow" :src="selectedTopicId === node.id ? selectedChevron : chevron" alt="" />
        </button>
      </div>
    </template>
    <div v-if="isSearching || showingProblems" class="problem-list-view">
      <template v-if="!isSearching">
        <div class="filter-grid">
          <SmoothSelect
            v-model="difficulty"
            label="题库难度"
            :options="[{ value: '', label: '全部难度' }, ...difficulties]"
          />
          <SmoothSelect
            v-model="platform"
            label="来源平台"
            :options="[{ value: '', label: '全部平台' }, 'LeetCode', '洛谷']"
          />
        </div>
      </template>
      <div v-for="group in groups" :key="group.id" class="library-group">
        <h3>{{ group.name }}</h3>
        <button
          v-for="problem in group.items"
          :key="problem.id"
          class="library-item"
          @click="$emit('open', problem)"
        >
          <div class="library-item-top">
            <strong>{{ problem.title }}</strong>
            <span v-if="completedIds.includes(problem.id)" class="library-completed">已完成</span>
          </div>
          <span class="library-meta">
            {{ problem.platform }} {{ problem.externalId }} · {{ problem.difficulty }}
          </span>
          <span class="library-tags">{{ problem.leafTopicIds.map(topicName).join(' / ') }}</span>
        </button>
      </div>
      <p v-if="!filtered.length" class="notice" role="status">
        {{
          isSearching
            ? '没有找到匹配的题目，试试其他名称或题号。'
            : '没有符合条件的题目，试试其他专题或难度。'
        }}
      </p>
      <button v-if="visible.length < filtered.length" class="secondary-button" @click="limit += 30">
        继续查看题目
      </button>
    </div>
  </section>
</template>
