import { streamChat } from './sse'

const apiBase = (import.meta.env.VITE_API_BASE || '/api').replace(/\/$/, '')

function sessionStreamUrl(sessionId, action) {
  return `${apiBase}/sessions/${sessionId}/${action}`
}

export function streamSessionChat(sessionId, body, handlers, signal) {
  return streamChat(sessionStreamUrl(sessionId, 'chat'), body, handlers, signal)
}

export function streamRegenerate(sessionId, body, handlers, signal) {
  return streamChat(sessionStreamUrl(sessionId, 'regenerate'), body, handlers, signal)
}

export function streamEdit(sessionId, body, handlers, signal) {
  return streamChat(sessionStreamUrl(sessionId, 'edit'), body, handlers, signal)
}
