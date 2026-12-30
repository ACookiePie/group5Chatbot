<template>
  <div class="chat-composer-wrap">
    <div v-if="error" class="chat-composer-error">
      <span>{{ error }}</span>
      <button type="button" aria-label="关闭错误提示" @click="emit('clearError')"><el-icon><Close /></el-icon></button>
    </div>
    <div v-if="attachedImage" class="chat-upload-preview">
      <img :src="attachedImage.previewUrl" :alt="attachedImage.name" />
      <div class="chat-upload-copy">
        <span>{{ attachedImage.name }}</span>
        <small>本地预览；发送时才上传到图片接口</small>
      </div>
      <button type="button" aria-label="移除待发送图片" @click="emit('removeImage')"><el-icon><Close /></el-icon></button>
    </div>
    <div class="chat-composer">
      <textarea
        :value="draft"
        rows="2"
        :disabled="streaming || disabled || archived"
        :placeholder="archived ? '会话已归档，仅可查看；请先在会话列表中取消归档' : '输入问题，或询问会员、预约、库存与公告…'"
        @input="onInput"
        @keydown.enter.exact.prevent="submit"
      ></textarea>
      <div class="chat-composer-bar">
        <div class="chat-composer-tools">
          <ImageUploader
            :disabled="disabled || archived"
            :streaming="streaming"
            :can-use-image="canUseImage"
            @attach="emit('attach', $event)"
          />
          <span v-if="!canUseImage" class="chat-model-hint">当前模型不支持图片</span>
        </div>
        <div class="chat-send-area">
          <small class="chat-send-hint">Enter 发送 · Shift+Enter 换行</small>
          <el-button
            v-if="streaming"
            type="danger"
            circle
            aria-label="停止生成"
            @click="emit('stop')"
          >
            <el-icon><VideoPause /></el-icon>
          </el-button>
          <el-button
            v-else
            type="primary"
            circle
            aria-label="发送"
            :disabled="disabled || archived || (!draft.trim() && !attachedImage)"
            @click="submit"
          >
            <el-icon><Promotion /></el-icon>
          </el-button>
        </div>
      </div>
    </div>
    <div class="chat-footnote">
      <el-icon><InfoFilled /></el-icon>
      回答仅供参考，涉及诊疗或用药请咨询执业医师或药师。
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Close, InfoFilled, Promotion, VideoPause } from '@element-plus/icons-vue'
import ImageUploader from './ImageUploader.vue'

const props = defineProps({
  modelValue: { type: String, default: '' },
  streaming: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  archived: { type: Boolean, default: false },
  canUseImage: { type: Boolean, default: false },
  attachedImage: { type: Object, default: null },
  error: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'send', 'stop', 'attach', 'removeImage', 'clearError'])

const draft = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value),
})

function onInput(event) {
  emit('update:modelValue', event.target.value)
}

function submit() {
  if (props.streaming || props.disabled || props.archived) return
  if (!draft.value.trim() && !props.attachedImage) return
  emit('send', draft.value.trim())
}
</script>
