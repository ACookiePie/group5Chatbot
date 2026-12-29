import axios from 'axios'

export const TOKEN_STORAGE_KEY = 'group5_chatbot_token'

let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

export class ApiError extends Error {
  constructor(message, code = -1, status = 0) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const payload = response.data
    if (payload && typeof payload.code === 'number') {
      if (payload.code !== 0) {
        throw new ApiError(payload.message || '请求失败', payload.code, response.status)
      }
      return payload.data
    }
    return payload
  },
  (error) => {
    const status = error.response?.status || 0
    const payload = error.response?.data
    const message =
      payload?.message ||
      (status === 0 ? '网络连接失败，请稍后重试' : '请求失败，请稍后重试')
    const apiError = new ApiError(message, payload?.code ?? -1, status)
    if (status === 401 && !error.config?.url?.startsWith('/auth/')) {
      unauthorizedHandler?.()
    }
    return Promise.reject(apiError)
  },
)

export default http
