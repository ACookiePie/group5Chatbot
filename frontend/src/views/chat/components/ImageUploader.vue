<template>
  <span class="chat-image-uploader">
    <input
      ref="fileInput"
      class="sr-only"
      type="file"
      accept="image/png,image/jpeg,image/webp"
      :disabled="disabled || streaming"
      @change="onChange"
    />
    <el-button
      text
      :disabled="disabled || streaming || !canUseImage"
      :title="canUseImage ? '选择 PNG/JPG/WebP 图片（不超过 5 MB）' : '当前模型不支持图片，请先切换到带视觉标记的模型'"
      @click="fileInput?.click()"
    >
      <el-icon><Picture /></el-icon>图片
    </el-button>
  </span>
</template>

<script setup>
import { ref } from 'vue'
import { Picture } from '@element-plus/icons-vue'

defineProps({
  disabled: { type: Boolean, default: false },
  streaming: { type: Boolean, default: false },
  canUseImage: { type: Boolean, default: false },
})
const emit = defineEmits(['attach'])
const fileInput = ref(null)

function onChange(event) {
  const file = event.target.files?.[0]
  if (file) emit('attach', file)
  event.target.value = ''
}
</script>
