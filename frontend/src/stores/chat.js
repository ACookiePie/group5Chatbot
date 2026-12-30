import { defineStore } from 'pinia'
import { toRaw } from 'vue'
import { ElMessage } from 'element-plus'
import { listModels } from '@/api/models'
import { createSession, getSession, listMessages, listSessions } from '@/api/session'
import { streamEdit, streamRegenerate, streamSessionChat } from '@/api/chat'
import { confirmAction, rejectAction } from '@/api/assistant'
import { uploadImage } from '@/api/upload'
import {
  mergeEarlierMessages,
  nextProposalStatus,
} from '@/views/chat/chat-utils'

let localSequence = 0
let sessionRequestSequence = 0
let historyRequestSequence = 0
let uploadRequestSequence = 0
const localId = () => `local-${++localSequence}`
const ACCEPTED_IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']
const MAX_IMAGE_BYTES = 5 * 1024 * 1024

function normalizeMessage(message) {
  return {
    ...message,
    content: message.content || '',
    status: message.status || 'success',
    model: message.model || '',
    imageUrls: Array.isArray(message.imageUrls) ? message.imageUrls : [],
    references: Array.isArray(message.references) ? message.references : [],
    toolCalls: Array.isArray(message.toolCalls) ? message.toolCalls : [],
    proposal: message.proposal || null,
    errorMsg: message.errorMsg || '',
  }
}

function createAssistant(model = '') {
  return normalizeMessage({
    id: localId(),
    role: 'assistant',
    content: '',
    status: 'streaming',
    model,
  })
}

export const useChatStore = defineStore('chat', {
  state: () => ({
    session: null,
    messages: [],
    models: [],
    selectedModel: '',
    isStreaming: false,
    uploading: false,
    loadingEarlier: false,
    activeController: null,
    attachedImage: null,
    loading: false,
    error: '',
    historyPage: 1,
    historySize: 50,
    historyTotal: 0,
  }),
  getters: {
    selectedModelInfo: (state) => state.models.find((item) => item.name === state.selectedModel) || null,
    canUseImage() {
      return Boolean(this.selectedModelInfo?.vision)
    },
    isArchived: (state) => Boolean(state.session && Number(state.session.archived) === 1),
    hasEarlierMessages: (state) => (
      state.historyTotal > 0 && state.historyPage * state.historySize < state.historyTotal
    ),
  },
  actions: {
    async loadModels() {
      const data = await listModels()
      const raw = Array.isArray(data?.models) ? data.models : []
      this.models = raw.filter(
        (item) => item && typeof item.name === 'string' && item.name.trim(),
      )
      if (!this.selectedModel || !this.models.some((item) => item.name === this.selectedModel)) {
        const preferred = data?.defaultModel
        this.selectedModel = this.models.some((item) => item.name === preferred)
          ? preferred
          : this.models[0]?.name || ''
      }
    },
    applySession(session) {
      this.session = session ? { ...session } : null
      if (
        session?.model &&
        this.models.some((item) => item.name === session.model)
      ) {
        this.selectedModel = session.model
      }
    },
    syncSession(session) {
      if (session && this.session && session.id === this.session.id) {
        this.session = { ...this.session, ...session }
        if (
          !this.isStreaming &&
          session.model &&
          this.models.some((item) => item.name === session.model)
        ) {
          this.selectedModel = session.model
        }
      }
    },
    async openSession(id) {
      if (this.isStreaming) this.stop()
      const requestId = ++sessionRequestSequence
      historyRequestSequence += 1
      uploadRequestSequence += 1
      this.uploading = false
      this.loadingEarlier = false
      this.loading = true
      this.error = ''
      this.removeImage()
      try {
        const [session, history] = await Promise.all([
          getSession(id),
          listMessages(id, { page: 1, size: this.historySize }),
        ])
        if (requestId !== sessionRequestSequence) return false
        this.applySession(session)
        const list = (history?.list || [])
          .filter((item) => item.status !== 'superseded')
          .sort((a, b) => Number(a.id) - Number(b.id))
          .map(normalizeMessage)
        this.messages = list
        this.historyPage = Number(history?.page) || 1
        this.historyTotal = Number(history?.total) || list.length
        return true
      } catch (error) {
        if (requestId !== sessionRequestSequence) return false
        this.messages = []
        this.session = null
        this.error = error?.message || '加载会话失败'
        return false
      } finally {
        if (requestId === sessionRequestSequence) this.loading = false
      }
    },
    async loadEarlierMessages() {
      if (!this.session || this.loading || this.loadingEarlier || this.isStreaming || !this.hasEarlierMessages) {
        return false
      }
      const sessionId = this.session.id
      const nextPage = this.historyPage + 1
      const requestId = ++historyRequestSequence
      this.loadingEarlier = true
      this.error = ''
      try {
        const history = await listMessages(sessionId, { page: nextPage, size: this.historySize })
        if (requestId !== historyRequestSequence || this.session?.id !== sessionId) return false
        const earlier = (history?.list || [])
          .filter((item) => item.status !== 'superseded')
          .map(normalizeMessage)
        this.messages = mergeEarlierMessages(this.messages, earlier)
        this.historyPage = Number(history?.page) || nextPage
        const total = Number(history?.total)
        if (Number.isFinite(total)) this.historyTotal = total
        return true
      } catch (error) {
        if (requestId === historyRequestSequence && this.session?.id === sessionId) {
          this.error = error?.message || '加载更早消息失败'
        }
        return false
      } finally {
        if (requestId === historyRequestSequence) this.loadingEarlier = false
      }
    },
    async openLatestOrCreate() {
      if (this.session?.id) {
        return { session: this.session, created: false }
      }
      const data = await listSessions({ page: 1, size: 1, archived: 0 })
      const latest = data?.list?.[0]
      if (latest) {
        if (this.isStreaming) this.stop()
        await this.openSession(latest.id)
        return { session: this.session, created: false }
      }
      const archived = await listSessions({ page: 1, size: 1, archived: 1 })
      const archivedLatest = archived?.list?.[0]
      if (archivedLatest) {
        if (this.isStreaming) this.stop()
        await this.openSession(archivedLatest.id)
        return { session: this.session, created: false }
      }
      return { session: null, created: false }
    },
    async createNewSession() {
      if (this.isStreaming) this.stop()
      sessionRequestSequence += 1
      historyRequestSequence += 1
      uploadRequestSequence += 1
      this.loading = false
      this.loadingEarlier = false
      this.uploading = false
      const session = await createSession({ model: this.selectedModel || undefined })
      this.applySession(session)
      this.messages = []
      this.historyPage = 1
      this.historyTotal = 0
      this.error = ''
      this.removeImage()
      return session
    },
    resetSession() {
      if (this.isStreaming) this.stop()
      sessionRequestSequence += 1
      historyRequestSequence += 1
      uploadRequestSequence += 1
      this.loading = false
      this.loadingEarlier = false
      this.uploading = false
      this.session = null
      this.messages = []
      this.historyPage = 1
      this.historyTotal = 0
      this.error = ''
      this.removeImage()
    },
    attachImage(file) {
      if (!file) return false
      if (!ACCEPTED_IMAGE_TYPES.includes(file.type)) {
        this.error = '仅接受 PNG、JPG 或 WebP 图片。'
        return false
      }
      if (file.size > MAX_IMAGE_BYTES) {
        this.error = '图片不能超过 5 MB。'
        return false
      }
      if (!this.canUseImage) {
        this.error = '当前模型不支持图片识别，请先切换到带“视觉”标记的模型。'
        return false
      }
      this.removeImage()
      this.attachedImage = {
        file,
        name: file.name,
        previewUrl: URL.createObjectURL(file),
      }
      this.error = ''
      return true
    },
    removeImage({ revoke = true } = {}) {
      if (revoke && this.attachedImage?.previewUrl) {
        URL.revokeObjectURL(this.attachedImage.previewUrl)
      }
      this.attachedImage = null
    },
    streamHandlers(assistant) {
      return {
        onStart: (data) => {
          if (data?.messageId !== undefined) assistant.id = data.messageId
          if (data?.userMessageId !== undefined) {
            for (let i = this.messages.length - 1; i >= 0; i -= 1) {
              const item = this.messages[i]
              if (item.role === 'user' && String(item.id).startsWith('local-')) {
                item.id = data.userMessageId
                break
              }
            }
          }
          if (data?.model) assistant.model = data.model
          if (data?.sessionId && this.session && this.session.id !== data.sessionId) {
            this.session.id = data.sessionId
          }
        },
        onDelta: (data) => {
          if (typeof data?.content === 'string') assistant.content += data.content
        },
        onToolCall: (data) => {
          if (!data?.name) return
          let index = -1
          for (let i = assistant.toolCalls.length - 1; i >= 0; i -= 1) {
            const item = assistant.toolCalls[i]
            if (item.name === data.name && item.status === 'start') {
              index = i
              break
            }
          }
          if (data.status === 'start') {
            assistant.toolCalls.push({ ...data })
          } else if (index >= 0) {
            assistant.toolCalls[index] = { ...assistant.toolCalls[index], ...data }
          } else {
            assistant.toolCalls.push({ ...data })
          }
        },
        onReference: (data) => {
          assistant.references = Array.isArray(data?.items) ? data.items : []
        },
        onProposal: (data) => {
          assistant.proposal = { ...data, status: 'PROPOSED', resultJson: null, busy: false }
        },
        onDone: (data) => {
          if (data?.status === 'error') assistant.status = 'error'
          else if (data?.status === 'aborted') assistant.status = 'aborted'
          else assistant.status = 'success'
          if (data?.model) assistant.model = data.model
          if (typeof data?.content === 'string') assistant.content = data.content
          assistant.usage = data || null
        },
        onError: (data) => {
          assistant.status = 'error'
          assistant.errorMsg = data?.message || '模型调用失败，请稍后重试。'
          this.error = assistant.errorMsg
        },
      }
    },
    async reloadMessages(sessionId = this.session?.id) {
      if (!sessionId) return
      try {
        const history = await listMessages(sessionId, { page: 1, size: this.historySize })
        if (this.session?.id !== sessionId) return
        this.messages = (history?.list || [])
          .filter((item) => item.status !== 'superseded')
          .sort((a, b) => Number(a.id) - Number(b.id))
          .map(normalizeMessage)
        this.historyPage = Number(history?.page) || 1
        this.historyTotal = Number(history?.total) || this.messages.length
      } catch {
        // 保留本地消息，刷新失败不应阻断对话
      }
    },
    async runStream(assistant, start, rollback = null, sessionIdArg = null) {
      const sessionId = sessionIdArg ?? this.session?.id
      this.isStreaming = true
      this.error = ''
      const controller = new AbortController()
      this.activeController = controller
      let started = false
      let needsReload = false
      let receivedDone = false
      let receivedError = false
      const baseHandlers = this.streamHandlers(assistant)
      const handlers = {
        ...baseHandlers,
        onStart: (data) => {
          started = true
          baseHandlers.onStart(data)
        },
        onDone: (data) => {
          receivedDone = true
          baseHandlers.onDone(data)
        },
        onError: (data) => {
          receivedError = true
          baseHandlers.onError(data)
        },
      }
      try {
        await start(handlers, controller.signal)
        if (assistant.status === 'streaming' && !receivedDone && !receivedError) {
          assistant.status = 'aborted'
          assistant.errorMsg = ''
          needsReload = true
        }
        if (assistant.status === 'error') needsReload = true
      } catch (error) {
        if (error?.name === 'AbortError') {
          if (assistant.status === 'streaming') assistant.status = 'aborted'
          if (!started && this.session?.id === sessionId) rollback?.()
        } else {
          if (!started && this.session?.id === sessionId) rollback?.()
          assistant.status = 'error'
          assistant.errorMsg = error?.message || '发送失败，请重试。'
          this.error = assistant.errorMsg
          if (started) needsReload = true
        }
      } finally {
        if (this.activeController === controller) {
          this.activeController = null
          this.isStreaming = false
        }
        if (this.session?.id === sessionId) {
          if (needsReload) await this.reloadMessages(sessionId)
          if (this.session?.id === sessionId) {
            try {
              const session = await getSession(sessionId)
              this.syncSession(session)
            } catch {
              // The conversation itself stays usable even if refreshing metadata fails.
            }
          }
        }
      }
      return started
    },

    async send(text) {
      if (this.isStreaming || this.uploading || this.isArchived) return false
      const clean = String(text ?? '').trim()
      const image = this.attachedImage
      if (!clean && !image) return false
      if (image && !this.canUseImage) {
        this.error = '当前模型不支持图片识别，请先切换到带“视觉”标记的模型。'
        return false
      }
      const model = this.selectedModel || this.session?.model || ''
      const uploadRequestId = ++uploadRequestSequence
      this.uploading = true
      try {
        let uploadedUrl = ''
        if (image) {
          try {
            const uploaded = await uploadImage(image.file)
            uploadedUrl = uploaded?.url || ''
            if (!uploadedUrl) throw new Error('图片上传失败')
          } catch (error) {
            if (uploadRequestId === uploadRequestSequence) {
              this.error = error?.message || '图片上传失败'
            }
            return false
          }
        }
        if (uploadRequestId !== uploadRequestSequence) return false
        if (!this.session?.id) {
          try {
            const session = await createSession({ model: model || undefined })
            if (uploadRequestId !== uploadRequestSequence) return false
            this.applySession(session)
            this.messages = []
            this.historyPage = 1
            this.historyTotal = 0
            this.error = ''
          } catch (error) {
            if (uploadRequestId === uploadRequestSequence) {
              this.error = error?.message || '新建会话失败'
            }
            return false
          }
        }
        const sessionId = this.session.id
        if (uploadRequestId !== uploadRequestSequence || this.session?.id !== sessionId) return false

        const imageUrls = uploadedUrl ? [uploadedUrl] : []
        const userMessage = normalizeMessage({
          id: localId(),
          role: 'user',
          content: clean,
          model,
          status: 'success',
          imageUrls,
          imagePreview: image?.previewUrl || '',
          imageName: image?.name || '',
        })
        this.messages.push(userMessage, createAssistant(model))
        const assistant = this.messages[this.messages.length - 1]
        this.attachedImage = null
        return await this.runStream(assistant, (handlers, signal) => (
          streamSessionChat(sessionId, { content: clean, model, imageUrls }, handlers, signal)
        ), () => {
          if (this.session?.id !== sessionId) return
          this.messages = this.messages.filter((item) => (
            toRaw(item) !== userMessage && toRaw(item) !== toRaw(assistant)
          ))
          if (image) this.attachedImage = image
        }, sessionId)
      } finally {
        if (uploadRequestId === uploadRequestSequence) this.uploading = false
      }
    },
    async regenerate(assistantId) {
      if (this.isStreaming || this.uploading || !this.session || this.isArchived) return false
      const sessionId = this.session.id
      const lastAssistantIndex = this.messages.map((item) => item.role).lastIndexOf('assistant')
      const assistantIndex = this.messages.findIndex((item) => item.id === assistantId)
      if (assistantIndex < 0 || assistantIndex !== lastAssistantIndex) return false
      const previousStatus = this.messages[assistantIndex].status
      this.messages[assistantIndex].status = 'superseded'
      this.messages.push(createAssistant(this.selectedModel || this.session.model || ''))
      const assistant = this.messages[this.messages.length - 1]
      return this.runStream(assistant, (handlers, signal) => (
        streamRegenerate(sessionId, { model: this.selectedModel || this.session.model }, handlers, signal)
      ), () => {
        if (this.session?.id !== sessionId) return
        this.messages[assistantIndex].status = previousStatus
        this.messages = this.messages.filter((item) => toRaw(item) !== toRaw(assistant))
      }, sessionId)
    },
    async editResend(messageId, text) {
      if (this.isStreaming || this.uploading || !this.session || this.isArchived) return false
      const sessionId = this.session.id
      const clean = String(text ?? '').trim()
      if (!clean) return false
      const index = this.messages.findIndex((item) => (
        item.role === 'user' && (item.id === messageId || String(item.id) === String(messageId))
      ))
      if (index < 0) return false
      const target = this.messages[index]
      if (target.status === 'superseded') return false
      const model = this.selectedModel || this.session.model || ''
      const imageUrls = Array.isArray(target.imageUrls) ? [...target.imageUrls] : []
      const targetBefore = { content: target.content, model: target.model }
      const laterMessages = this.messages.slice(index + 1).map((item) => ({ item, status: item.status }))
      for (let i = index + 1; i < this.messages.length; i += 1) {
        this.messages[i].status = 'superseded'
      }
      target.content = clean
      target.model = model
      this.messages.push(createAssistant(model))
      const assistant = this.messages[this.messages.length - 1]
      return this.runStream(assistant, (handlers, signal) => (
        streamEdit(sessionId, { messageId, content: clean, model, imageUrls }, handlers, signal)
      ), () => {
        if (this.session?.id !== sessionId) return
        target.content = targetBefore.content
        target.model = targetBefore.model
        for (const entry of laterMessages) entry.item.status = entry.status
        this.messages = this.messages.filter((item) => toRaw(item) !== toRaw(assistant))
      }, sessionId)
    },
    async handleAction(message, decision) {
      const proposal = message?.proposal
      if (!proposal || proposal.busy || proposal.status !== 'PROPOSED') return
      proposal.busy = true
      proposal.resultJson = null
      try {
        const result = decision === 'confirm'
          ? await confirmAction(proposal.actionId)
          : await rejectAction(proposal.actionId)
        proposal.status = String(result?.status || (decision === 'confirm' ? 'EXECUTED' : 'REJECTED')).toUpperCase()
        proposal.resultJson = result?.resultJson ?? null
        ElMessage.success(decision === 'confirm' ? '已确认' : '已取消')
      } catch (error) {
        proposal.status = nextProposalStatus(decision, error?.code)
        proposal.resultJson = JSON.stringify({ error: error?.message || '操作失败' })
        ElMessage.error(error?.message || '操作失败')
      } finally {
        proposal.busy = false
      }
    },
    stop() {
      this.activeController?.abort()
    },
  },
})
