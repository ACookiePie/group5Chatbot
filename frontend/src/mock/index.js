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

// Mock 覆盖范围：认证/账户/设置、公告与知识库（只读）、会话、预约、服务单、会员选项及 3 号写接口。
// 未覆盖管理后台用户/统计/配置/审计/限流、库存、个人用量等接口，请求仍会落到真实后端。
const mockAccounts = new Map([
  ['admin', { id: 1, username: 'admin', password: 'admin123', nickname: '系统管理员', avatar: '', phone: '', role: 'admin', status: 1, lastLoginTime: null, createTime: '2026-12-01 09:00:00' }],
  ['user', { id: 2, username: 'user', password: 'user1234', nickname: '普通店员', avatar: '', phone: '', role: 'user', status: 1, lastLoginTime: null, createTime: '2026-12-01 09:00:00' }],
])
let nextUserId = 3

const mockPlatformModels = [
  {
    name: 'qwen-plus',
    label: '通义千问 Plus',
    alias: '',
    enabled: true,
    vision: false,
    tools: true,
    temperature: null,
    maxTokens: null,
    reasoningEffort: null,
    contextWindow: null,
  },
  {
    name: 'qwen-vl-plus',
    label: '通义千问 VL',
    alias: '',
    enabled: true,
    vision: true,
    tools: false,
    temperature: null,
    maxTokens: null,
    reasoningEffort: null,
    contextWindow: null,
  },
]
const mockSettings = { theme: 'system', active: '', services: [] }
function enabledMockModels() {
  return mockPlatformModels.filter((item) => item.enabled !== false)
}

const mockAnnouncements = [
  {
    id: 1,
    title: '冬至养生小贴士',
    content: '冬季注意保暖，饮食温补，具体调理请咨询门店药师。',
    pinned: true,
    status: true,
    startTime: '2026-12-01T09:00:00',
    endTime: '2026-12-31T18:00:00',
  },
]

const mockKnowledge = [
  {
    id: 1,
    name: '黄芪',
    alias: '绵芪',
    category: '补虚药',
    nature: '甘，微温',
    meridian: '肺、脾经',
    effects: '补气升阳，固表止汗',
    notes: '',
    contraindication: '',
    source: '《中国药典》2020年版',
    tags: '补气|固表',
    status: true,
  },
]

function mockFail(code, message) {
  return { __mockError: { code, message } }
}

function headerValue(headers, name) {
  if (!headers) return ''
  if (typeof headers.get === 'function') return headers.get(name) || ''
  return headers[name] || headers[name.toLowerCase()] || ''
}

function currentMockAccount(config) {
  const auth = headerValue(config.headers, 'Authorization')
  const token = auth.startsWith('Bearer ') ? auth.slice(7) : ''
  if (!token.startsWith('mock-token.')) return null
  const account = mockAccounts.get(token.slice('mock-token.'.length))
  return account && account.status === 1 ? account : null
}

function publicUser(account) {
  const { password, ...user } = account
  return { ...user }
}

function sessionFor(account) {
  return {
    token: `mock-token.${account.username}`,
    tokenType: 'Bearer',
    expiresAt: '2027-12-29 10:00:00',
    user: publicUser(account),
  }
}

function settingsView() {
  return {
    theme: mockSettings.theme,
    active: mockSettings.active,
    services: mockSettings.services.map((service) => ({
      ...service,
      models: [...service.models],
    })),
  }
}

function requireMockAccount(config) {
  const account = currentMockAccount(config)
  return account ? { account } : { error: mockFail(40100, '未登录或登录已过期') }
}

function requireMockAdmin(config) {
  const { account, error } = requireMockAccount(config)
  if (error) return { error }
  return account.role === 'admin' ? { account } : { error: mockFail(40300, '无权限') }
}

const routes = {
  'GET /api/health': () => 'up',
  'GET /api/models': () => {
    const enabled = enabledMockModels()
    const active = mockSettings.services.find(
      (service) => service.enabled && service.id === mockSettings.active,
    )
    const models = active
      ? enabled.filter((item) => active.models.includes(item.name))
      : enabled
    const preferred = active?.model || 'qwen-plus'
    const defaultModel = models.some((item) => item.name === preferred)
      ? preferred
      : models[0]?.name || ''
    return { defaultModel, models }
  },
  'GET /api/models/catalog': () => ({ models: enabledMockModels() }),
  // 认证 / 账户 / 设置（1、4 号）
  'POST /api/auth/login': (config) => {
    const { username = '', password = '' } = safeBody(config)
    const account = mockAccounts.get(String(username).trim())
    if (!account || account.password !== password) return mockFail(40100, '用户名或密码错误')
    if (account.status !== 1) return mockFail(40102, '账号已禁用')
    account.lastLoginTime = '2026-12-29 10:00:00'
    return sessionFor(account)
  },
  'POST /api/auth/register': (config) => {
    const body = safeBody(config)
    const username = String(body.username ?? '').trim()
    const password = String(body.password ?? '')
    if (!/^[A-Za-z0-9_]{4,32}$/.test(username)) return mockFail(40001, '用户名需为 4-32 位字母、数字或下划线')
    if (!/^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(password)) return mockFail(40001, '密码需为 8-64 位且包含字母和数字')
    if (mockAccounts.has(username)) return mockFail(40900, '用户名已存在')
    const account = {
      id: nextUserId++,
      username,
      password,
      nickname: String(body.nickname ?? '').trim() || username,
      avatar: '',
      phone: String(body.phone ?? '').trim(),
      role: 'user',
      status: 1,
      lastLoginTime: '2026-12-29 10:00:00',
      createTime: '2026-12-29 10:00:00',
    }
    mockAccounts.set(username, account)
    return sessionFor(account)
  },
  'POST /api/auth/logout': (config) => {
    const { error } = requireMockAccount(config)
    return error || null
  },
  'GET /api/user/me': (config) => {
    const { account, error } = requireMockAccount(config)
    return error || publicUser(account)
  },
  'PUT /api/user/profile': (config) => {
    const { account, error } = requireMockAccount(config)
    if (error) return error
    const body = safeBody(config)
    const nickname = String(body.nickname ?? '').trim()
    if (nickname.length < 2 || nickname.length > 30) return mockFail(40001, '昵称长度为 2-30 个字符')
    account.nickname = nickname
    account.avatar = String(body.avatar ?? '').trim()
    account.phone = String(body.phone ?? '').trim()
    return publicUser(account)
  },
  'PUT /api/user/password': (config) => {
    const { account, error } = requireMockAccount(config)
    if (error) return error
    const { oldPassword = '', newPassword = '' } = safeBody(config)
    if (oldPassword !== account.password) return mockFail(40001, '原密码错误')
    if (!/^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(newPassword)) return mockFail(40001, '新密码需为 8-64 位且包含字母和数字')
    account.password = newPassword
    return null
  },
  'GET /api/settings': (config) => {
    const { error } = requireMockAccount(config)
    return error || settingsView()
  },
  'PUT /api/settings': (config) => {
    const { error } = requireMockAccount(config)
    if (error) return error
    const body = safeBody(config)
    if (!['system', 'light', 'dark'].includes(body.theme)) {
      return mockFail(40001, '主题无效')
    }
    if (
      !Array.isArray(body.services) ||
      body.services.length > 30 ||
      typeof body.active !== 'string'
    ) {
      return mockFail(40001, '服务配置无效')
    }
    const available = new Set(enabledMockModels().map((item) => item.name))
    const ids = new Set()
    const saved = []
    for (const service of body.services) {
      if (
        !service ||
        !/^[a-zA-Z0-9_-]{1,64}$/.test(service.id || '') ||
        ids.has(service.id) ||
        !String(service.name || '').trim() ||
        String(service.name).trim().length > 80
      ) {
        return mockFail(40001, '服务名称或编号无效')
      }
      ids.add(service.id)
      if (
        service.params != null ||
        (service.options && Object.keys(service.options).length)
      ) {
        return mockFail(40001, '模型参数由平台统一维护，个人无需配置参数')
      }
      const models = Array.isArray(service.models)
        ? [...new Set(service.models.filter((name) => typeof name === 'string' && name))]
        : service.model
          ? [service.model]
          : []
      if (models.some((name) => !available.has(name))) {
        return mockFail(40001, '请选择平台已启用的模型')
      }
      let model = String(service.model || '')
      if (!models.length) {
        if (service.enabled !== false) {
          return mockFail(40001, '已启用的方案至少勾选一个模型')
        }
        model = ''
      } else if (!model) {
        model = models[0]
      }
      if (!models.includes(model)) {
        return mockFail(40001, '默认模型必须是已勾选的模型')
      }
      saved.push({
        id: service.id,
        name: String(service.name).trim(),
        enabled: service.enabled !== false,
        model,
        models,
      })
    }
    if (
      body.active &&
      !saved.some(
        (service) =>
          service.enabled && service.id === body.active && service.models.length,
      )
    ) {
      return mockFail(40001, '默认方案已停用或不存在')
    }
    mockSettings.theme = body.theme
    mockSettings.active = body.active
    mockSettings.services = saved
    return settingsView()
  },
  'PUT /api/settings/theme': (config) => {
    const { error } = requireMockAccount(config)
    if (error) return error
    const { theme } = safeBody(config)
    if (!['system', 'light', 'dark'].includes(theme)) return mockFail(40001, '主题无效')
    mockSettings.theme = theme
    return settingsView()
  },

  // 公告 / 知识库（只读）
  'GET /api/announcements': () => mockAnnouncements.filter((item) => item.status),
  'GET /api/admin/announcements': (config) => {
    const { error } = requireMockAdmin(config)
    return error || mockAnnouncements
  },
  'GET /api/knowledge': () => mockKnowledge.filter((item) => item.status),
  'GET /api/admin/knowledge': (config) => {
    const { error } = requireMockAdmin(config)
    return error || mockKnowledge
  },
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
    const result = handler(config, url)
    const body = result?.__mockError
      ? { code: result.__mockError.code, message: result.__mockError.message, data: null }
      : { code: 0, message: 'ok', data: result }
    return {
      data: body,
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
