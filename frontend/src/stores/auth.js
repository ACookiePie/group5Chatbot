import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import { TOKEN_STORAGE_KEY } from '@/api/http'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem(TOKEN_STORAGE_KEY) || '',
    user: null,
    initialized: false,
  }),
  getters: {
    isAuthenticated: (state) => Boolean(state.token && state.user),
    isAdmin: (state) => state.user?.role === 'ADMIN',
    displayName: (state) => state.user?.nickname || state.user?.username || '',
  },
  actions: {
    applySession(session) {
      this.token = session.token
      this.user = session.user
      this.initialized = true
      localStorage.setItem(TOKEN_STORAGE_KEY, session.token)
    },
    clearSession() {
      this.token = ''
      this.user = null
      this.initialized = true
      localStorage.removeItem(TOKEN_STORAGE_KEY)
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
        return true
      } catch {
        this.clearSession()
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
        this.clearSession()
      }
    },
    async updateProfile(payload) {
      this.user = await authApi.updateProfile(payload)
      return this.user
    },
    async changePassword(payload) {
      await authApi.changePassword(payload)
      this.clearSession()
    },
  },
})
