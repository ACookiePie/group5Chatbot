<template>
  <el-select
    :model-value="modelValue"
    :disabled="disabled || !models.length"
    class="model-select"
    :placeholder="models.length ? '选择模型' : '暂无可用模型'"
    @update:model-value="onChange"
  >
    <el-option v-for="m in models" :key="m.name" :label="m.label || m.name" :value="m.name">
      <span>{{ m.label || m.name }}</span>
      <el-tag v-if="m.vision" size="small" type="success" class="vision-tag">视觉</el-tag>
    </el-option>
    <template #empty>
      <div class="model-select-empty">
        平台暂无可用模型，请联系管理员在「平台配置」中添加
      </div>
    </template>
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