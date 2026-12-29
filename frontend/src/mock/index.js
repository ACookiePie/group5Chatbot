const routes = {
  'GET /api/health': () => 'up',
  'GET /api/models': () => ({
    defaultModel: 'qwen-plus',
    models: [
      { name: 'qwen-plus', label: '通义千问 Plus', vision: false, tools: true },
      { name: 'qwen-vl-plus', label: '通义千问 VL', vision: true, tools: false },
    ],
  }),
  'GET /api/announcements': () => ({
    list: [
      {
        id: 1,
        title: '冬至养生小贴士',
        content: '冬季注意保暖，饮食温补，具体调理请咨询门店药师。',
        pinned: 1,
        startTime: '2026-12-01 09:00:00',
        endTime: '2026-12-31 18:00:00',
      },
    ],
    total: 1,
    page: 1,
    size: 20,
  }),
  'POST /api/upload/image': () => ({ url: '/uploads/mock/demo.png', fileId: 1 }),
  'POST /api/assistant/actions/1/confirm': () => ({ actionId: 1, status: 'EXECUTED' }),
  'POST /api/assistant/actions/1/reject': () => ({ actionId: 1, status: 'REJECTED' }),
}

const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

export function mockAdapter(config) {
  const method = (config.method || 'get').toUpperCase()
  const url = config.url.startsWith('/') ? config.url : `/${config.url}`
  const handler = routes[`${method} ${url}`]
  if (!handler) return undefined
  return async () => {
    await delay(200)
    return {
      data: { code: 0, message: 'ok', data: handler(config) },
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    }
  }
}

export async function mockStreamChat(url, body, handlers = {}, signal) {
  const sleep = (ms) => new Promise((resolve, reject) => {
    const timer = setTimeout(resolve, ms)
    signal?.addEventListener('abort', () => {
      clearTimeout(timer)
      reject(new DOMException('aborted', 'AbortError'))
    })
  })
  if (handlers.onStart) handlers.onStart({ messageId: 1, sessionId: 1, model: 'qwen-plus' })
  if (handlers.onReference) {
    handlers.onReference({
      items: [{ knowledgeId: 1, name: '黄芪', summary: '补气升阳，固表止汗', source: '《中国药典》2020年版（科普整理）' }],
    })
  }
  const text = '这是 Mock 回复：黄芪为补虚药，味甘微温，归肺、脾经。以上内容仅供参考，不构成诊疗建议。'
  for (const ch of text) {
    await sleep(30)
    if (handlers.onDelta) handlers.onDelta({ content: ch })
  }
  if (handlers.onDone) {
    handlers.onDone({ messageId: 1, status: 'success', model: 'qwen-plus', promptTokens: 10, completionTokens: text.length, latencyMs: 900, refused: false })
  }
}