<script setup>
import Ring from './Ring.vue'
import { computed } from 'vue'
const props = defineProps({ activity: Object, date: String })
const greeting = computed(() => {
  const hour = new Date().getHours()
  return hour < 6 ? '夜深了' : hour < 12 ? '早上好' : hour < 18 ? '下午好' : '晚上好'
})
defineEmits(['calendar'])
</script>
<template>
  <header class="hero" :class="{ done: activity.todayPracticed }">
    <button @click="$emit('calendar')" aria-label="查看训练日历" aria-haspopup="dialog">
      {{ date }}
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 5h16v16H4zM4 10h16M8 3v4m8-4v4" /></svg>
    </button>
    <h1>{{ greeting }}，{{ activity.todayPracticed ? '真棒！' : '来练题' }}</h1>
    <div class="streak">
      <Ring :value="activity.todayPracticed" :total="1">{{ activity.todayPracticed }}/1</Ring>
      <div>
        <b
          ><svg viewBox="0 0 30 36" aria-hidden="true">
            <path fill="#ff8238" d="M14 0Q24 7 22 17Q26 15 26 11C40 42 -8 44 3 14Q5 19 8 19Q6 13 14 0" />
            <path fill="#ffe35b" d="M14 12C15 20 5 21 9 30Q15 38 21 30Q25 23 14 12" /></svg
          >{{ activity.streak }} 天</b
        >
        <p>连续打卡 · {{ activity.todayPracticed ? '今日目标已完成' : '每日目标 1 题' }}</p>
      </div>
    </div>
  </header>
</template>
