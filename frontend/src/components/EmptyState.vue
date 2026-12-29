<template>
  <div class="empty-state">
    <el-empty :description="text" />
  </div>
</template>

<script setup>
defineProps({
  text: { type: String, default: '暂无数据' },
})
</script>

<style scoped>
.empty-state {
  padding: 16px 0;
}
</style>