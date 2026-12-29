<script setup>
import { problems, topicGroups } from '../data/problems.js'
defineEmits(['enter'])
const categories = topicGroups.map((node) => ({
  ...node,
  count: problems.filter((p) => p.topicIds.includes(node.id)).length,
}))
const icons = {
  basics: 'M8 6l-6 6 6 6m8-12 6 6-6 6M14 3l-4 18',
  'data-structures': 'M2 7l10-5 10 5-10 5zM2 12l10 5 10-5M2 17l10 5 10-5',
  search: 'M17 10a7 7 0 1 0-14 0 7 7 0 0 0 14 0Zm-2 5 6 6',
  dp: 'M3 3h18v18H3zM3 12h18M12 3v18',
  graph: 'M12 6v6M5 17v-5h14v5M9 2h6v4H9ZM2 17h6v5H2Zm14 0h6v5h-6Z',
  math: 'M4 7h6M7 4v6M14 7h6M4 14l6 6m0-6-6 6m10-5h6m-6 4h6',
  greedy: 'M3 18l7-8 4 4 7-10m-7 0h7v7',
  strings: 'M4 8V4h16v4m-8-4v16m-4 0h8',
}
</script>
<template>
  <div class="category-grid">
    <button
      v-for="node in categories"
      :key="node.id"
      class="category-card"
      :disabled="!node.count"
      @click="$emit('enter', node)"
    >
      <span class="category-card-top">
        <span class="category-icon"
          ><svg viewBox="0 0 24 24" aria-hidden="true"><path :d="icons[node.id]" /></svg
        ></span>
        <span class="list-chevron">›</span>
      </span>
      <span class="category-copy">
        <strong>{{ node.name }}</strong>
        <small>{{ node.count }} 题</small>
      </span>
    </button>
  </div>
</template>
