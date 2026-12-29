import { mockStreamChat } from '@/mock'

const EVENT_HANDLERS = {
  start: 'onStart',
  delta: 'onDelta',
  tool_call: 'onToolCall',
  reference: 'onReference',
  action_proposal: 'onProposal',
  done: 'onDone',
  error: 'onError',
}

function dispatch(handlers, event, data) {
  const key = EVENT_HANDLERS[event] || event
  const fn = handlers[key]
  if (typeof fn === 'function') {
    fn(data)
  }
}

function parseFrame(frame, handlers) {
  let event = 'message'
  const dataLines = []
  for (const line of frame.split('\n')) {
    if (line.startsWith(':')) continue
    if (line.startsWith('event:')) {
      event = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trim())
    }
  }
  if (!dataLines.length) return
  try {
    dispatch(handlers, event, JSON.parse(dataLines.join('\n')))
  } catch (e) {
    console.warn('sse frame parse failed', event, e)
  }
}

export async function streamChat(url, body, handlers = {}, signal) {
  if (import.meta.env.VITE_USE_MOCK === 'true') {
    return mockStreamChat(url, body, handlers, signal)
  }
  const token = localStorage.getItem('token')
  const res = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(body ?? {}),
    signal,
  })
  if (!res.ok || !res.body) {
    let message = `连接失败(${res.status})`
    try {
      const err = await res.json()
      message = err.message || message
    } catch (e) {
      // ignore
    }
    throw new Error(message)
  }
  const reader = res.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      const frame = buffer.slice(0, idx).replace(/\r/g, '')
      buffer = buffer.slice(idx + 2)
      parseFrame(frame, handlers)
    }
  }
}