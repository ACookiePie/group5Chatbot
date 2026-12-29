<template>
  <div class="error-state">
    <span class="text">{{ text }}</span>
    <el-button link type="primary" @click="emit('retry')">重试</el-button>
  </div>
</template>

<script setup>
defineProps({
  text: { type: String, default: '加载失败' },
})
const emit = defineEmits(['retry'])
</script>

<style scoped>
.error-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 16px 0;
  color: var(--el-color-danger);
}
</style>