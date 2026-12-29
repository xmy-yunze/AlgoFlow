<script setup>
import Bolt from './Bolt.vue'
defineProps({ active: String, secondary: Boolean })
defineEmits(['navigate'])
const tabs = [
  ['today', '今日', 'M3 10 12 2l9 8v10q0 1-1 1h-5v-7H9v7H4q-1 0-1-1Z'],
  ['practice', '刷题', 'M3 4q5-1 9 2 4-3 9-2v15q-5-1-9 2-4-3-9-2ZM12 6v15'],
  ['coach', '教练'],
  ['review', '记录', 'M5 3h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2V5q0-2 2-2Z'],
  ['profile', '我的', 'M7.5 7a4.5 4.5 0 1 0 9 0 4.5 4.5 0 1 0-9 0M3.5 21a8.5 7 0 0 1 17 0Z'],
]
</script>
<template>
  <div class="app-shell" :class="{ 'secondary-shell': secondary }">
    <slot />
    <nav v-if="!secondary" class="tabbar" aria-label="底部导航">
      <button
        v-for="[id, name, path] in tabs"
        :key="id"
        :aria-current="active === id ? 'page' : undefined"
        @click="$emit('navigate', id)"
      >
        <Bolt v-if="id === 'coach'" />
        <svg v-else viewBox="0 0 24 24" aria-hidden="true">
          <path :d="path" />
          <path v-if="id === 'review'" d="M8 9h8M8 14h5" :stroke="active === id ? 'white' : 'currentColor'" />
          <path v-if="id === 'practice' && active === id" d="M12 7v12" stroke="white" />
        </svg>
        {{ name }}
      </button>
    </nav>
  </div>
</template>
