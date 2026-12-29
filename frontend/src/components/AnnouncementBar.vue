<template>
  <div v-if="visible && current" class="announcement-bar">
    <el-tag v-if="current.pinned" size="small" type="danger">置顶</el-tag>
    <span class="title">{{ current.title }}</span>
    <span class="content">{{ current.content }}</span>
    <el-button link type="primary" size="small" @click="close">关闭</el-button>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  announcements: { type: Array, default: () => [] },
})
const emit = defineEmits(['close'])

const visible = ref(true)
const current = computed(() => {
  if (!props.announcements.length) return null
  return [...props.announcements].sort((a, b) => (b.pinned || 0) - (a.pinned || 0))[0]
})

watch(() => props.announcements, () => {
  visible.value = true
})

function close() {
  visible.value = false
  emit('close')
}
</script>

<style scoped>
.announcement-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 14px;
}
.announcement-bar .title {
  font-weight: 600;
}
.announcement-bar .content {
  flex: 1;
  color: var(--el-text-color-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>