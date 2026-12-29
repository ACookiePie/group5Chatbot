import { reactive } from 'vue'

const state = reactive({
  theme: localStorage.getItem('theme') || 'system',
})

function prefersDark() {
  return window.matchMedia('(prefers-color-scheme: dark)').matches
}

export function applyTheme(theme = state.theme) {
  const dark = theme === 'dark' || (theme === 'system' && prefersDark())
  document.documentElement.classList.toggle('dark', dark)
}

export function setTheme(theme) {
  state.theme = theme
  localStorage.setItem('theme', theme)
  applyTheme(theme)
}

export function initTheme() {
  applyTheme()
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => {
    if (state.theme === 'system') applyTheme()
  })
}

export function useThemeStore() {
  return { state, setTheme, applyTheme, initTheme }
}