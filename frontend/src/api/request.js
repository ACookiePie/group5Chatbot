import axios from 'axios'
import { ElMessage } from 'element-plus'
import { mockAdapter } from '@/mock'

export class ApiError extends Error {
  constructor(code, message) {
    super(message)
    this.code = code
  }
}

const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 30000,
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  if (USE_MOCK) {
    const adapter = mockAdapter(config)
    if (adapter) {
      config.adapter = adapter
    }
  }
  return config
})

let authNotified = false

function isCredentialRequest(config) {
  const url = config?.url || ''
  return url.startsWith('/auth/login') || url.startsWith('/auth/register')
}

export function handleError(code, message) {
  if ([40100, 40101, 40102].includes(code)) {
    if (authNotified) return
    authNotified = true
    localStorage.removeItem('token')
    ElMessage.error('登录已失效，请重新登录')
    const onAuthPage = window.location.pathname === '/login' || window.location.pathname === '/register'
    if (!onAuthPage) {
      const redirect = encodeURIComponent(window.location.pathname + window.location.search)
      window.location.href = `/login?redirect=${redirect}`
    } else if (window.location.pathname !== '/login' || window.location.search) {
      window.location.href = '/login'
    }
    setTimeout(() => { authNotified = false }, 1500)
    return
  }
  if (code === 42900) {
    ElMessage.error('请求过于频繁，请稍后再试')
    return
  }
  ElMessage.error(message || '请求失败')
}

request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      if (isCredentialRequest(response.config)) {
        return Promise.reject(new ApiError(body.code, body.message))
      }
      handleError(body.code, body.message)
      return Promise.reject(new ApiError(body.code, body.message))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const code = body?.code ?? status ?? -1
    const message = body?.message || (status ? `请求失败(${status})` : '网络异常，请检查网络或稍后重试')
    if (isCredentialRequest(error.config)) {
      return Promise.reject(new ApiError(code, message))
    }
    handleError(code, message)
    return Promise.reject(new ApiError(code, message))
  }
)

export const get = (url, params, config = {}) => request.get(url, { params, ...config })
export const post = (url, data, config = {}) => request.post(url, data, config)
export const put = (url, data, config = {}) => request.put(url, data, config)
export const del = (url, config = {}) => request.delete(url, config)

export default request
