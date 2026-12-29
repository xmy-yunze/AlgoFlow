<script setup>
defineProps({ value: Number, total: Number })
</script>
<template>
  <div class="ring">
    <svg viewBox="0 0 100 100" aria-hidden="true">
      <circle cx="50" cy="50" r="43" stroke="currentColor" opacity=".14" />
      <circle
        v-if="value && total"
        cx="50"
        cy="50"
        r="43"
        class="arc"
        pathLength="100"
        stroke-dasharray="100"
        :stroke-dashoffset="100 - 100 * Math.min(value / total, 1)"
      />
    </svg>
    <strong
      ><slot>{{ total ? Math.round((value / total) * 100) + '%' : '—' }}</slot></strong
    >
  </div>
</template>
