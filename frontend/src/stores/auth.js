import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'

const TOKEN_KEY = 'token'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: null,
    initialized: false,
    restoreError: '',
  }),
  getters: {
    isAuthenticated: (state) => Boolean(state.token && state.user),
    isAdmin: (state) => String(state.user?.role || '').toLowerCase() === 'admin',
    displayName: (state) => state.user?.nickname || state.user?.username || '',
  },
  actions: {
    applySession(session) {
      this.token = session.token
      this.user = session.user
      this.initialized = true
      this.restoreError = ''
      localStorage.setItem(TOKEN_KEY, session.token)
    },
    async clearSession() {
      this.token = ''
      this.user = null
      this.initialized = true
      this.restoreError = ''
      localStorage.removeItem(TOKEN_KEY)
      try {
        const { useChatStore } = await import('@/stores/chat')
        const chat = useChatStore()
        chat.stop()
        chat.resetSession()
      } catch {
        // Pinia 尚未初始化时忽略清理
      }
    },
    async login(credentials) {
      const session = await authApi.login(credentials)
      this.applySession(session)
      return session.user
    },
    async register(form) {
      const session = await authApi.register(form)
      this.applySession(session)
      return session.user
    },
    async restore() {
      if (!this.token) {
        this.initialized = true
        return false
      }
      try {
        this.user = await authApi.getCurrentUser()
        this.restoreError = ''
        return true
      } catch (error) {
        if ([40100, 40101, 40102].includes(Number(error?.code))) {
          await this.clearSession()
        } else {
          this.restoreError = error.message || '登录状态恢复失败'
        }
        return false
      } finally {
        this.initialized = true
      }
    },
    async logout() {
      try {
        if (this.token) {
          await authApi.logout()
        }
      } finally {
        await this.clearSession()
      }
    },
    async updateProfile(payload) {
      this.user = await authApi.updateProfile(payload)
      return this.user
    },
    async changePassword(payload) {
      await authApi.changePassword(payload)
      await this.clearSession()
    },
  },
})
