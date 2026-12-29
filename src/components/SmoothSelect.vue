<script setup>
import { ref } from 'vue'
const props = defineProps({ modelValue: [String, Number], label: String, options: Array, placeholder: { type: String, default: '请选择' } })
const emit = defineEmits(['update:modelValue', 'change'])
const open = ref(false)
const valueOf = option => typeof option === 'object' ? option.value : option
const labelOf = option => typeof option === 'object' ? option.label : option
function choose(option) { emit('update:modelValue', valueOf(option)); emit('change'); open.value = false }
</script>

<template>
  <div class="smooth-select" @keydown.esc="open = false">
    <span class="smooth-label">{{ label }}</span>
    <button
      class="smooth-trigger"
      type="button"
      :aria-label="label"
      :aria-expanded="open"
      @click="open = !open"
    >
      {{ labelOf(options.find(o => valueOf(o) === modelValue) ?? '') || placeholder }}
      <span aria-hidden="true">⌄</span>
    </button>
    <div v-if="open" class="smooth-panel">
      <button
        v-for="option in options"
        :key="valueOf(option)"
        type="button"
        :class="{ selected: valueOf(option) === modelValue }"
        @click="choose(option)"
      >
        {{ labelOf(option) }}
        <span v-if="valueOf(option) === modelValue" aria-hidden="true">✓</span>
      </button>
    </div>
  </div>
</template>
