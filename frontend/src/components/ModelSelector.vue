<template>
  <el-select
    :model-value="modelValue"
    :disabled="disabled"
    placeholder="选择模型"
    style="width: 220px"
    @update:model-value="onChange"
  >
    <el-option v-for="m in models" :key="m.name" :label="m.label || m.name" :value="m.name">
      <span>{{ m.label || m.name }}</span>
      <el-tag v-if="m.vision" size="small" type="success" style="margin-left: 6px">视觉</el-tag>
    </el-option>
  </el-select>
</template>

<script setup>
const props = defineProps({
  modelValue: { type: String, default: '' },
  models: { type: Array, default: () => [] },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue'])

function onChange(value) {
  emit('update:modelValue', value)
}
</script>