<template>
  <el-card shadow="never" class="ref-card">
    <div class="head">
      <span class="name">{{ item.name }}</span>
      <el-tag v-if="item.category" size="small">{{ item.category }}</el-tag>
    </div>
    <div v-if="item.summary" class="summary">{{ item.summary }}</div>
    <div v-if="item.source" class="source">出处：{{ item.source }}</div>
    <div class="tips">仅供参考，不构成诊疗建议</div>
  </el-card>
</template>

<script setup>
defineProps({
  item: { type: Object, required: true },
})
</script>

<style scoped>
.ref-card {
  font-size: 13px;
}
.ref-card .head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 4px;
}
.ref-card .name {
  font-weight: 600;
}
.ref-card .summary {
  color: var(--el-text-color-regular);
}
.ref-card .source,
.ref-card .tips {
  margin-top: 4px;
  color: var(--el-text-color-secondary);
}
</style>