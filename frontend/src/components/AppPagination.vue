<template>
  <div class="pagination-wrap">
    <el-pagination
      background
      layout="total, sizes, prev, pager, next"
      :page-sizes="[10, 20, 50]"
      :current-page="page"
      :page-size="size"
      :total="total"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />
  </div>
</template>

<script setup>
const props = defineProps({
  page: { type: Number, default: 1 },
  size: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
})
const emit = defineEmits(['change', 'update:page', 'update:size'])

function onPageChange(p) {
  emit('update:page', p)
  emit('change', { page: p, size: props.size })
}

function onSizeChange(s) {
  emit('update:size', s)
  emit('update:page', 1)
  emit('change', { page: 1, size: s })
}
</script>

<style scoped>
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>