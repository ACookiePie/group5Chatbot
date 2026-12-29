<template>
  <article class="chat-message" :class="message.role">
    <div v-if="isAssistant" class="chat-avatar" aria-hidden="true">
      <el-icon><MagicStick /></el-icon>
    </div>
    <div class="chat-message-body">
      <div class="chat-meta">
        <strong>{{ isAssistant ? '本草小助手' : '我' }}</strong>
        <span v-if="isAssistant" class="chat-status-text">{{ statusText }}</span>
        <span v-if="message.model" class="chat-model-tag">{{ message.model }}</span>
      </div>

      <template v-if="isUser">
        <div class="chat-user-bubble">
          <img
            v-if="previewImage"
            class="chat-user-image"
            :src="previewImage"
            :alt="message.imageName || '用户上传图片'"
          />
          <p v-if="message.content">{{ message.content }}</p>
        </div>
        <div v-if="canEdit" class="chat-message-actions chat-user-actions">
          <el-button text size="small" @click="emit('edit', message)">
            <el-icon><EditPen /></el-icon>编辑重发
          </el-button>
        </div>
      </template>

      <template v-else>
        <div v-if="message.toolCalls?.length" class="chat-tool-trace">
          <div v-for="(tool, index) in message.toolCalls" :key="`${tool.name}-${index}`" class="chat-tool-row">
            <span class="chat-tool-badge"><el-icon><Tools /></el-icon></span>
            <div class="chat-tool-copy">
              <strong>{{ tool.name }}</strong>
              <small>{{ toolText(tool) }}</small>
            </div>
            <el-tag size="small" :type="tool.status === 'start' ? 'warning' : 'success'">
              {{ tool.status === 'start' ? '调用中' : '已返回' }}
            </el-tag>
          </div>
        </div>

        <div v-if="message.content" class="chat-assistant-content">
          <MarkdownRenderer :content="message.content" />
        </div>
        <div v-else-if="message.status === 'streaming'" class="chat-typing">
          <i></i><i></i><i></i><span>正在连接知识与业务工具</span>
        </div>

        <div v-if="message.references?.length" class="chat-references">
          <div class="chat-references-title">
            <span><el-icon><CollectionTag /></el-icon>参考知识条目</span>
            <small>{{ message.references.length }} 条来源</small>
          </div>
          <KnowledgeRefCard
            v-for="(item, index) in message.references"
            :key="item.knowledgeId || item.name || index"
            :item="item"
          />
        </div>

        <div v-if="message.proposal" class="chat-proposal">
          <ConfirmActionCard
            :proposal="message.proposal"
            :status="message.proposal.status || 'PROPOSED'"
            @confirm="emit('confirm', message)"
            @reject="emit('reject', message)"
          />
          <p v-if="proposalResult" class="chat-proposal-result">{{ proposalResult }}</p>
        </div>

        <p v-if="message.errorMsg" class="chat-message-error">{{ message.errorMsg }}</p>
        <p v-if="message.status === 'aborted'" class="chat-status-note">已停止生成，已保留已生成内容。</p>

        <div v-if="message.status !== 'streaming'" class="chat-message-actions">
          <el-button text size="small" @click="copyContent">
            <el-icon><CopyDocument /></el-icon>复制
          </el-button>
          <el-button v-if="canRegenerate" text size="small" @click="emit('regenerate', message)">
            <el-icon><Refresh /></el-icon>重新生成
          </el-button>
        </div>
      </template>
    </div>
  </article>
</template>

<script setup>
import { computed } from 'vue'
import {
  CollectionTag,
  CopyDocument,
  EditPen,
  MagicStick,
  Refresh,
  Tools,
} from '@element-plus/icons-vue'
import MarkdownRenderer from './MarkdownRenderer.vue'
import KnowledgeRefCard from '@/components/KnowledgeRefCard.vue'
import ConfirmActionCard from '@/components/ConfirmActionCard.vue'

const props = defineProps({
  message: { type: Object, required: true },
  canRegenerate: { type: Boolean, default: false },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['copy', 'regenerate', 'edit', 'confirm', 'reject'])

const isUser = computed(() => props.message.role === 'user')
const isAssistant = computed(() => props.message.role === 'assistant')
const previewImage = computed(() => props.message.imagePreview || props.message.imageUrls?.[0] || '')

const statusText = computed(() => {
  const map = {
    streaming: '正在整理回答',
    success: 'AI 助手',
    aborted: '已停止生成',
    error: '生成失败',
    superseded: '已替换的旧回复',
  }
  return map[props.message.status] || 'AI 助手'
})

function toolText(tool) {
  if (tool.status === 'start') return '正在处理，请稍候'
  return tool.summary || (tool.durationMs ? `耗时 ${tool.durationMs} ms` : '已返回')
}

const proposalResult = computed(() => {
  const raw = props.message.proposal?.resultJson
  if (!raw) return ''
  if (typeof raw === 'object') return raw.message || JSON.stringify(raw)
  try {
    const parsed = JSON.parse(raw)
    return parsed?.message || raw
  } catch {
    return raw
  }
})

function copyContent() {
  emit('copy', props.message.content)
}
</script>
