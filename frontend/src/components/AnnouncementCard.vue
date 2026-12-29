<template>
  <el-card shadow="never" class="announcement-card">
    <div class="head">
      <el-tag v-if="announcement.pinned" size="small" type="danger">置顶</el-tag>
      <span class="title">{{ announcement.title }}</span>
    </div>
    <div class="content">{{ announcement.content }}</div>
    <div v-if="announcement.startTime || announcement.endTime" class="time">
      {{ announcement.startTime || '长期' }} 至 {{ announcement.endTime || '长期' }}
    </div>
  </el-card>
</template>

<script setup>
defineProps({
  announcement: { type: Object, required: true },
})
</script>

<style scoped>
.announcement-card .head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
}
.announcement-card .title {
  font-weight: 600;
}
.announcement-card .content {
  color: var(--el-text-color-regular);
  white-space: pre-wrap;
}
.announcement-card .time {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>