<template>
  <div class="chat-page">
    <SessionSidebar
      ref="sidebarRef"
      :active-id="chat.session?.id"
      @select="handleSelectSession"
      @updated="handleSessionUpdated"
      @deleted="handleSessionDeleted"
    />

    <section class="chat-main">
      <header class="chat-header">
        <div class="chat-heading">
          <span class="chat-heading-mark"><el-icon><MagicStick /></el-icon></span>
          <div>
            <h1>{{ chat.session?.title || 'AI 对话' }}</h1>
            <p>基于审核知识资料 · 对话与业务协作</p>
          </div>
        </div>
        <div class="chat-header-tools">
          <ModelSelector
            :model-value="chat.selectedModel"
            :models="chat.models"
            :disabled="chat.isStreaming || chat.uploading"
            @update:model-value="handleModelChange"
          />
          <el-button
            circle
            class="chat-theme-toggle"
            :aria-label="theme.state.dark ? '切换到日间模式' : '切换到夜间模式'"
            :title="theme.state.dark ? '切换到日间模式' : '切换到夜间模式'"
            @click="theme.toggleTheme()"
          >
            <el-icon><Sunny v-if="theme.state.dark" /><Moon v-else /></el-icon>
          </el-button>
          <el-button
            circle
            class="chat-tool-toggle"
            :class="{ active: toolsOpen }"
            :aria-label="toolsOpen ? '关闭业务助手工具' : '打开业务助手工具'"
            :title="toolsOpen ? '关闭业务助手工具' : '打开业务助手工具'"
            @click="toolsOpen = !toolsOpen"
          >
            <el-icon><Tools /></el-icon>
          </el-button>
        </div>
      </header>

      <div v-if="modelsError" class="chat-models-error" role="alert">
        <span>模型列表加载失败：{{ modelsError }}</span>
        <el-button size="small" :loading="modelsLoading" @click="loadModels"
          >重试</el-button
        >
      </div>
      <div
        v-else-if="!chat.models.length && !chat.loading"
        class="chat-models-empty"
        role="status"
      >
        平台暂未配置可用模型，请联系管理员在「平台配置」中添加平台模型目录。
      </div>

      <div ref="scrollRef" class="chat-messages">
        <div v-if="chat.loading" class="chat-loading">正在加载对话…</div>
        <template v-else>
          <button
            v-if="chat.hasEarlierMessages"
            type="button"
            class="chat-show-superseded"
            :disabled="chat.loadingEarlier || chat.isStreaming"
            @click="handleLoadEarlier"
          >
            {{ chat.loadingEarlier ? '正在加载更早消息…' : '加载更早消息' }}
          </button>
          <div v-if="!activeMessages.length" class="chat-welcome">
            <div class="chat-welcome-mark"><el-icon><Sunny /></el-icon></div>
            <p class="chat-eyebrow">HERBAL KNOWLEDGE ASSISTANT</p>
            <h2>你好，我是本草小助手</h2>
            <p class="chat-welcome-copy">查询已审核的中医药知识，也可以协助查询会员、预约、库存和公告。</p>
            <div class="chat-boundary">
              <el-icon><InfoFilled /></el-icon>
              用于一般知识查询；涉及个人诊疗或用药，请咨询专业人员。
            </div>
            <div class="chat-suggestions">
              <button v-for="item in suggestions" :key="item.text" type="button" @click="ask(item.text)">
                <strong>{{ item.title }}</strong>
                <small>{{ item.hint }}</small>
              </button>
            </div>
          </div>

          <template v-else>
            <button
              v-if="supersededCount"
              type="button"
              class="chat-show-superseded"
              @click="showSuperseded = !showSuperseded"
            >
              {{ showSuperseded ? '隐藏已替换的旧回复' : `显示已替换的旧回复（${supersededCount}）` }}
            </button>
            <MessageItem
              v-for="message in displayMessages"
              :key="message.id"
              :message="message"
              :can-regenerate="canRegenerate(message)"
              :can-edit="canEdit(message)"
              @copy="handleCopy"
              @regenerate="handleRegenerate"
              @edit="handleEdit"
              @confirm="handleConfirm"
              @reject="handleReject"
            />
          </template>
        </template>
      </div>

      <ChatInput
        v-model="draft"
        :streaming="chat.isStreaming"
        :disabled="chat.loading || chat.uploading"
        :archived="chat.isArchived"
        :can-use-image="chat.canUseImage"
        :attached-image="chat.attachedImage"
        :error="chat.error"
        @send="handleSend"
        @stop="chat.stop"
        @attach="handleAttach"
        @remove-image="chat.removeImage()"
        @clear-error="chat.error = ''"
      />
    </section>

    <aside v-if="toolsOpen" class="chat-tools-panel">
      <div class="chat-tools-head">
        <div>
          <p class="chat-eyebrow">TOOLBOX</p>
          <h2>智能助手工具</h2>
        </div>
        <el-button text circle aria-label="关闭业务助手工具" @click="toolsOpen = false">
          <el-icon><Close /></el-icon>
        </el-button>
      </div>
      <p class="chat-tools-intro">点击示例问题快速发起对话，可查看助手的工具调用轨迹；写操作只生成待确认提案。</p>

      <div class="chat-tools-label">只读查询</div>
      <button v-for="item in queryExamples" :key="item.text" type="button" @click="runExample(item.text)">
        <span><strong>{{ item.title }}</strong><small>{{ item.hint }}</small></span>
        <el-icon><ArrowRight /></el-icon>
      </button>

      <div class="chat-tools-label chat-tools-label-write">需要确认的写操作</div>
      <button
        v-for="item in writeExamples"
        :key="item.text"
        type="button"
        class="chat-write-tool"
        @click="runExample(item.text)"
      >
        <span><strong>{{ item.title }}</strong><small>{{ item.hint }}</small></span>
        <el-icon><ArrowRight /></el-icon>
      </button>

      <div class="chat-safety-note">
        <el-icon><Lock /></el-icon>
        <span>写操作只有确认后才会执行；回答仅供参考，涉及诊疗或用药请咨询专业人员。</span>
      </div>
    </aside>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Close,
  InfoFilled,
  Lock,
  MagicStick,
  Moon,
  Sunny,
  Tools,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { useThemeStore } from '@/stores/theme'
import ModelSelector from '@/components/ModelSelector.vue'
import SessionSidebar from '@/components/SessionSidebar.vue'
import ChatInput from './components/ChatInput.vue'
import MessageItem from './components/MessageItem.vue'

const route = useRoute()
const router = useRouter()
const chat = useChatStore()
const auth = useAuthStore()
const theme = useThemeStore()

const sidebarRef = ref(null)
const scrollRef = ref(null)
const draft = ref('')
const toolsOpen = ref(false)
const showSuperseded = ref(false)
const modelsError = ref('')
const modelsLoading = ref(false)
let ready = false
let syncingRoute = false
let pendingRoute = false

const activeMessages = computed(() => chat.messages.filter((item) => item.status !== 'superseded'))
const supersededCount = computed(() => chat.messages.length - activeMessages.value.length)
const displayMessages = computed(() => (showSuperseded.value ? chat.messages : activeMessages.value))

const suggestions = computed(() => {
  const items = [
    { title: '查询中药知识', text: '黄芪有哪些一般性知识？', hint: '查看条目与来源引用' },
    { title: '查询预约服务', text: '帮我查一下预约状态', hint: '查看预约进度' },
    { title: '查询库存', text: '黄芪饮片库存还有多少？', hint: '库存与低库存提示' },
    { title: '创建预约', text: '请帮我预约一次中医体质咨询，时间是明天上午9点半', hint: '先展示待确认内容' },
  ]
  if (auth.isAdmin) {
    items.splice(1, 0, { title: '查询会员档案', text: '帮我查一下会员李女士', hint: '仅管理员可用' })
  }
  return items
})

const queryExamples = computed(() => {
  const items = [
    { title: '中药知识', text: '黄芪有哪些一般性知识？', hint: '已发布条目与来源引用' },
    { title: '预约与服务单', text: '帮我查一下预约状态', hint: '查看预约进度' },
    { title: '库存查询', text: '黄芪饮片库存还有多少？', hint: '库存数量和低库存提示' },
  ]
  if (auth.isAdmin) {
    items.push({ title: '会员档案', text: '帮我查一下会员李女士', hint: '仅管理员，手机号脱敏' })
  }
  return items
})

const writeExamples = [
  { title: '创建预约', text: '请帮我预约一次中医体质咨询，时间是明天上午9点半', hint: '先展示待确认内容' },
  { title: '库存入库', text: '请帮黄芪饮片入库10袋', hint: '确认前不写入' },
]

function scrollToBottom() {
  nextTick(() => {
    if (scrollRef.value) scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  })
}

watch(
  () => [chat.messages.at(-1)?.id, chat.messages.at(-1)?.content?.length || 0, chat.isStreaming],
  scrollToBottom,
)
watch(
  () => chat.isStreaming,
  (streaming, wasStreaming) => {
    if (wasStreaming && !streaming) sidebarRef.value?.refresh?.()
  },
)

function handleModelChange(value) {
  chat.selectedModel = value
}

function handleSelectSession(session) {
  if (Number(route.params.sessionId) === session.id) return
  router.push({ name: 'chat-session', params: { sessionId: session.id } })
}

function handleSessionUpdated(session) {
  chat.syncSession(session)
}

function handleSessionDeleted(id) {
  if (chat.session?.id !== Number(id)) return
  chat.resetSession()
  router.replace({ name: 'chat' })
}

async function applyRouteSession() {
  const param = route.params.sessionId
  if (!param) {
    if (chat.session?.id) {
      await router.replace({ name: 'chat-session', params: { sessionId: chat.session.id } })
      return
    }
    try {
      const result = await chat.openLatestOrCreate()
      if (!result.session) return
      if (route.params.sessionId) return
      await router.replace({ name: 'chat-session', params: { sessionId: result.session.id } })
    } catch (error) {
      chat.error = error?.message || '打开会话失败'
    }
    return
  }
  const numeric = Number(param)
  if (!Number.isFinite(numeric)) {
    chat.error = '会话编号无效'
    return
  }
  if (chat.session?.id === numeric && !chat.loading) return
  await chat.openSession(numeric)
}

async function syncRouteSession() {
  if (!ready) {
    pendingRoute = true
    return
  }
  if (syncingRoute) {
    pendingRoute = true
    return
  }
  syncingRoute = true
  try {
    do {
      pendingRoute = false
      await applyRouteSession()
    } while (pendingRoute)
  } finally {
    syncingRoute = false
  }
}

async function loadModels() {
  modelsLoading.value = true
  try {
    await chat.loadModels()
    modelsError.value = ''
  } catch (error) {
    modelsError.value = error?.message || '加载模型列表失败'
  } finally {
    modelsLoading.value = false
  }
}

onMounted(async () => {
  await loadModels()
  ready = true
  await syncRouteSession()
})

watch(
  () => route.params.sessionId,
  () => {
    syncRouteSession()
  },
)

async function handleLoadEarlier() {
  const el = scrollRef.value
  const previousHeight = el?.scrollHeight || 0
  const loaded = await chat.loadEarlierMessages()
  if (!loaded) return
  await nextTick()
  if (el) el.scrollTop += el.scrollHeight - previousHeight
}

async function handleSend(text) {
  if (chat.loading || chat.uploading || chat.isArchived) return
  const value = String(text ?? draft.value ?? '')
  if (!value.trim() && !chat.attachedImage) return
  const hadSession = Boolean(chat.session?.id)
  const accepted = await chat.send(value)
  if (!accepted) return
  draft.value = ''
  if (!hadSession && chat.session?.id) {
    sidebarRef.value?.refresh?.()
    if (!route.params.sessionId) {
      await router.replace({ name: 'chat-session', params: { sessionId: chat.session.id } })
    }
  }
}

async function ask(text) {
  if (chat.isStreaming) return
  draft.value = text
  await handleSend(text)
}

function runExample(text) {
  toolsOpen.value = false
  ask(text)
}

function handleAttach(file) {
  chat.attachImage(file)
}

async function handleCopy(text) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('剪贴板不可用')
  }
}

async function handleRegenerate(message) {
  if (chat.isArchived || chat.isStreaming) return
  showSuperseded.value = false
  await chat.regenerate(message.id)
}

async function handleEdit(message) {
  if (chat.isArchived || chat.isStreaming || !canEdit(message)) return
  const original = String(message.content || '')
  let value
  try {
    const result = await ElMessageBox.prompt(
      '保存后将重新生成此消息之后的回复，原有回复会被替换。',
      '编辑消息',
      {
        inputValue: original,
        inputType: 'textarea',
        confirmButtonText: '保存并重新生成',
        cancelButtonText: '取消',
        inputValidator: (input) => (String(input ?? '').trim() ? true : '消息内容不能为空'),
      },
    )
    value = result.value
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error('打开编辑框失败')
    }
    return
  }
  const text = String(value ?? '').trim()
  if (!text || text === original.trim()) return
  showSuperseded.value = false
  await chat.editResend(message.id, text)
}

async function handleConfirm(message) {
  await chat.handleAction(message, 'confirm')
}

async function handleReject(message) {
  await chat.handleAction(message, 'reject')
}

function canRegenerate(message) {
  if (!message || message.role !== 'assistant') return false
  if (chat.isArchived || chat.isStreaming || message.status !== 'success' || message.proposal) return false
  const lastAssistant = [...chat.messages].reverse().find((item) => item.role === 'assistant' && item.status !== 'superseded')
  return lastAssistant?.id === message.id
}

function canEdit(message) {
  if (!message || message.role !== 'user') return false
  if (chat.isArchived || chat.isStreaming || message.status === 'superseded') return false
  return true
}
</script>
