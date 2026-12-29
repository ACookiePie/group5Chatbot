import request from '@/api/request'
import { reactive } from 'vue'

const state = reactive({
  theme: localStorage.getItem('theme') || 'system',
  dark: false,
})

function prefersDark() {
  return window.matchMedia('(prefers-color-scheme: dark)').matches
}

export function applyTheme(theme = state.theme) {
  const dark = theme === 'dark' || (theme === 'system' && prefersDark())
  state.dark = dark
  document.documentElement.classList.toggle('dark', dark)
  document.documentElement.style.colorScheme = dark ? 'dark' : 'light'
}

export function setTheme(theme) {
  state.theme = theme
  localStorage.setItem('theme', theme)
  applyTheme(theme)
}

export function toggleTheme() {
  const next = state.dark ? 'light' : 'dark'
  setTheme(next)
  saveTheme(next).catch(() => {})
}

export function initTheme() {
  applyTheme()
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => {
    if (state.theme === 'system') applyTheme()
  })
}

export function useThemeStore() {
  return { state, setTheme, toggleTheme, applyTheme, initTheme }
}
let version = 0
let pending
export function fetchSettings() {
  const token = localStorage.getItem('token')
  if (pending && pending.token === token) return pending.promise
  const seq = ++version
  const promise = request.get('/settings').then(settings => {
    if (seq === version && token === localStorage.getItem('token')) setTheme(settings.theme)
    return settings
  }).finally(() => { if (pending?.promise === promise) pending = null })
  pending = { token, promise }
  return promise
}

export async function saveSettings(next) {
  const token = localStorage.getItem('token')
  const result = await request.put('/settings', next)
  version++
  pending = null
  if (token === localStorage.getItem('token')) setTheme(result.theme)
  return result
}

export async function saveTheme(theme) {
  const token = localStorage.getItem('token')
  const result = await request.put('/settings/theme', { theme })
  version++
  pending = null
  const saved = result?.theme ?? theme
  if (token === localStorage.getItem('token')) setTheme(saved)
  return { ...result, theme: saved }
}
