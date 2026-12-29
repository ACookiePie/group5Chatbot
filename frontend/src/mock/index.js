const mockSessions = [
  { id: 1, title: '黄芪的功效介绍', model: 'qwen-plus', pinned: 0, archived: 0, createTime: '2026-12-28 10:00:00', updateTime: '2026-12-28 10:05:00' },
  { id: 2, title: '冬季养生咨询', model: 'qwen-plus', pinned: 1, archived: 0, createTime: '2026-12-28 11:00:00', updateTime: '2026-12-28 11:10:00' },
  { id: 3, title: '已归档的旧会话', model: 'qwen-plus', pinned: 0, archived: 1, createTime: '2026-12-27 09:00:00', updateTime: '2026-12-27 09:30:00' },
]

const mockAppointments = [
  { id: 1, memberId: 1, memberName: '张伟', project: '艾灸调理', appointTime: '2026-12-30 15:00:00', status: 'PENDING', remark: '' },
  { id: 2, memberId: 2, memberName: '李娜', project: '推拿理疗', appointTime: '2026-12-29 17:00:00', status: 'CONFIRMED', remark: '' },
  { id: 3, memberId: 5, memberName: '陈静', project: '头部按摩', appointTime: '2026-12-28 15:00:00', status: 'DONE', remark: '' },
]

const mockServiceOrders = [
  { id: 1, memberId: 1, memberName: '张伟', project: '艾灸调理', serverName: '王药师', startTime: '2026-12-29 15:00:00', status: 'IN_PROGRESS', materialNote: '' },
  { id: 2, memberId: 5, memberName: '陈静', project: '头部按摩', serverName: '王药师', startTime: '2026-12-28 15:00:00', status: 'DONE', materialNote: '' },
]

const mockMemberOptions = [
  { id: 1, name: '张伟', phoneMasked: '138****0001', level: '金卡' },
  { id: 2, name: '李娜', phoneMasked: '138****0002', level: '银卡' },
  { id: 5, name: '陈静', phoneMasked: '138****0005', level: '银卡' },
]

function filterMemberOptions(config) {
  const keyword = ((config.params || {}).keyword || '').trim()
  return mockMemberOptions.filter((item) => !keyword || item.name.includes(keyword) || item.phoneMasked.includes(keyword))
}

function paged(list, config) {
  const params = config.params || {}
  const page = Number(params.page || 1)
  const size = Number(params.size || 20)
  return {
    list: list.slice((page - 1) * size, page * size),
    total: list.length,
    page,
    size,
  }
}

function filterSessions(config) {
  const params = config.params || {}
  const archived = Number(params.archived || 0)
  const keyword = (params.keyword || '').trim()
  const list = mockSessions
    .filter((item) => item.archived === archived)
    .filter((item) => !keyword || item.title.includes(keyword))
    .sort((a, b) => b.pinned - a.pinned || b.updateTime.localeCompare(a.updateTime))
  return paged(list, config)
}

function filterRows(source) {
  return (config) => {
    const params = config.params || {}
    const status = params.status || ''
    const memberName = (params.memberName || '').trim()
    const list = source
      .filter((item) => !status || item.status === status)
      .filter((item) => !memberName || item.memberName.includes(memberName))
    return paged(list, config)
  }
}

function safeBody(config) {
  try {
    if (typeof config.data === 'string') return JSON.parse(config.data)
    return config.data || {}
  } catch (e) {
    return {}
  }
}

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

  // 3 号：会话管理 / 预约 / 服务单
  'GET /api/sessions': filterSessions,
  'POST /api/sessions': (config) => ({
    id: 100,
    title: (safeBody(config).title || '').trim() || '新对话',
    model: safeBody(config).model || '',
    pinned: 0,
    archived: 0,
    createTime: '2026-12-29 10:00:00',
    updateTime: '2026-12-29 10:00:00',
  }),
  'GET /api/members/options': filterMemberOptions,
  'GET /api/appointments': filterRows(mockAppointments),
  'GET /api/service-orders': filterRows(mockServiceOrders),
}

const patterns = [
  { method: 'PUT', test: /^\/api\/sessions\/\d+$/, handler: (config, url) => ({ id: Number(url.split('/').pop()), ...safeBody(config) }) },
  { method: 'PUT', test: /^\/api\/sessions\/\d+\/rename$/, handler: (config, url) => ({ id: Number(url.split('/')[3]), ...safeBody(config) }) },
  { method: 'DELETE', test: /^\/api\/sessions\/\d+$/, handler: () => null },
  { method: 'GET', test: /^\/api\/sessions\/\d+\/messages$/, handler: () => ({ list: [], total: 0, page: 1, size: 20 }) },
  { method: 'POST', test: /^\/api\/appointments$/, handler: (config) => ({ id: 100, status: 'PENDING', memberName: '示例会员', ...safeBody(config) }) },
  { method: 'PUT', test: /^\/api\/appointments\/\d+$/, handler: (config, url) => ({ id: Number(url.split('/').pop()), status: 'PENDING', memberName: '示例会员', ...safeBody(config) }) },
  { method: 'PUT', test: /^\/api\/appointments\/\d+\/status$/, handler: (config, url) => ({ id: Number(url.split('/')[3]), ...safeBody(config) }) },
  { method: 'DELETE', test: /^\/api\/appointments\/\d+$/, handler: () => null },
  { method: 'POST', test: /^\/api\/service-orders$/, handler: (config) => ({ id: 100, status: 'IN_PROGRESS', memberName: '示例会员', ...safeBody(config) }) },
  { method: 'PUT', test: /^\/api\/service-orders\/\d+$/, handler: (config, url) => ({ id: Number(url.split('/').pop()), status: 'IN_PROGRESS', memberName: '示例会员', ...safeBody(config) }) },
  { method: 'PUT', test: /^\/api\/service-orders\/\d+\/status$/, handler: (config, url) => ({ id: Number(url.split('/')[3]), ...safeBody(config) }) },
  { method: 'DELETE', test: /^\/api\/service-orders\/\d+$/, handler: () => null },
]

const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

export function mockAdapter(config) {
  const method = (config.method || 'get').toUpperCase()
  const rawUrl = config.url || ''
  const url = rawUrl.startsWith('/api/') ? rawUrl : `/api${rawUrl.startsWith('/') ? rawUrl : `/${rawUrl}`}`
  const exact = routes[`${method} ${url}`]
  const matched = exact || patterns.find((p) => p.method === method && p.test.test(url))
  if (!matched) return undefined
  const handler = exact || matched.handler
  return async () => {
    await delay(200)
    return {
      data: { code: 0, message: 'ok', data: handler(config, url) },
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
