import { expect, test } from '@playwright/test'

const sseHeaders = {
  'content-type': 'text/event-stream; charset=utf-8',
  'cache-control': 'no-cache',
}

const sse = (frames) => frames
  .map((frame) => `event: ${frame.event}\ndata: ${JSON.stringify(frame.data)}\n\n`)
  .join('')

const session = {
  id: 1,
  title: '黄芪的基础知识',
  model: 'qwen-plus',
  pinned: 0,
  archived: 0,
  createTime: '2026-12-30 00:00:00',
  updateTime: '2026-12-30 00:00:00',
}

const assistantContent = [
  '公式示例：$x^2 + y^2 = z^2$',
  '',
  '$$x^2$$',
  '',
  '```js',
  'const a = 1',
  '```',
].join('\n')

function message(id, role, content, extra = {}) {
  return {
    id,
    sessionId: 1,
    role,
    content,
    model: 'qwen-plus',
    status: 'success',
    imageUrls: [],
    references: [],
    toolCalls: [],
    proposal: null,
    errorMsg: '',
    createTime: '2026-12-30 00:00:00',
    updateTime: '2026-12-30 00:00:00',
    ...extra,
  }
}

const initialMessages = [
  message(1, 'user', '请介绍黄芪'),
  message(2, 'assistant', assistantContent),
]

async function openChat(page, handlers = {}) {
  const state = {
    messages: (handlers.initialMessages || initialMessages).map((item) => ({ ...item })),
    chatBody: null,
    editBody: null,
    confirmCount: 0,
    rejectCount: 0,
    createdSessions: 0,
  }
  const sessionData = { ...session, ...(handlers.session || {}) }
  await page.addInitScript(() => localStorage.setItem('token', 'fixture'))
  await page.route('**/api/**', async (route) => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    if (!path.startsWith('/api/')) return route.continue()
    const method = request.method()
    if (method === 'POST' && /^\/api\/sessions\/\d+\/chat$/.test(path)) {
      state.chatBody = request.postDataJSON()
      if (handlers.chat) return handlers.chat({ route, state, request })
      return route.fulfill({ status: 400, json: { code: 40001, message: '参数校验失败' } })
    }
    if (method === 'POST' && path === '/api/sessions/1/edit') {
      state.editBody = request.postDataJSON()
      if (handlers.edit) return handlers.edit({ route, state, request })
      return route.fulfill({ json: { code: 0, data: null } })
    }
    if (method === 'POST' && /^\/api\/assistant\/actions\/\d+\/confirm$/.test(path)) {
      state.confirmCount += 1
      if (handlers.confirm) return handlers.confirm({ route, state, request })
      return route.fulfill({
        json: { code: 0, data: { actionId: 12, status: 'EXECUTED', resultJson: '{"message":"已执行"}' } },
      })
    }
    if (method === 'POST' && /^\/api\/assistant\/actions\/\d+\/reject$/.test(path)) {
      state.rejectCount += 1
      if (handlers.reject) return handlers.reject({ route, state, request })
      return route.fulfill({
        json: { code: 0, data: { actionId: 12, status: 'REJECTED', resultJson: null } },
      })
    }
    if (path === '/api/user/me') {
      return route.fulfill({ json: { code: 0, data: { id: 2, username: 'tester', nickname: '测试用户', role: 'admin', status: 1 } } })
    }
    if (path === '/api/models') {
      return route.fulfill({
        json: {
          code: 0,
          data: {
            defaultModel: 'qwen-plus',
            models: [
              { name: 'qwen-plus', label: '通义千问 Plus', vision: false, tools: true },
              { name: 'qwen-vl-plus', label: '通义千问 VL', vision: true, tools: true },
            ],
          },
        },
      })
    }
    if (path === '/api/settings') {
      return route.fulfill({ json: { code: 0, data: { theme: 'system', active: '', services: [] } } })
    }
    if (method === 'POST' && path === '/api/sessions') {
      state.createdSessions += 1
      if (handlers.createSession) return handlers.createSession({ route, state, request })
      return route.fulfill({ json: { code: 0, data: { ...sessionData, id: 2, title: '新对话' } } })
    }
    if (path === '/api/sessions') {
      if (handlers.sessions) return handlers.sessions({ route, state, request })
      return route.fulfill({ json: { code: 0, data: { list: [sessionData], total: 1, page: 1, size: 50 } } })
    }
    if (path === '/api/sessions/1') {
      return route.fulfill({ json: { code: 0, data: sessionData } })
    }
    if (path === '/api/sessions/1/messages') {
      if (handlers.messages) return handlers.messages({ route, state, request })
      return route.fulfill({
        json: { code: 0, data: { list: state.messages, total: state.messages.length, page: 1, size: 50 } },
      })
    }
    if (path === '/api/announcements') {
      return route.fulfill({ json: { code: 0, data: { list: [], total: 0, page: 1, size: 20 } } })
    }
    return route.fulfill({ json: { code: 0, data: null } })
  })
  await page.goto('/chat')
  await expect(page.locator('.chat-page')).toBeVisible()
  await expect(page.locator('.chat-message')).toHaveCount(state.messages.length)
  return state
}

test('Markdown 渲染 KaTeX 公式、块级公式与代码高亮', async ({ page }) => {
  await openChat(page)
  await expect(page.locator('.chat-markdown .katex').first()).toBeVisible()
  await expect(page.locator('.chat-markdown .katex-display')).toHaveCount(1)
  await expect(page.locator('.chat-markdown pre.hljs code')).toContainText('const a = 1')
  const text = await page.locator('.chat-markdown').innerText()
  expect(text).not.toContain('<span class="katex"')
})

test('预校验失败时回滚乐观消息并保留输入', async ({ page }) => {
  await openChat(page)
  const input = page.locator('.chat-composer textarea')
  await input.fill('会失败的问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-composer-error')).toContainText('参数校验失败')
  await expect(page.locator('.chat-message')).toHaveCount(2)
  await expect(input).toHaveValue('会失败的问题')
})

test('SSE 开始后出错会从后端重新加载消息', async ({ page }) => {
  await openChat(page, {
    chat: ({ route, state }) => {
      state.messages = [
        ...state.messages,
        message(50, 'user', '会中断的问题'),
        message(51, 'assistant', '部分回答', { status: 'error', errorMsg: '模型调用失败，请稍后重试。' }),
      ]
      return route.fulfill({
        status: 200,
        headers: sseHeaders,
        body: sse([
          { event: 'start', data: { messageId: 51, userMessageId: 50, sessionId: 1, model: 'qwen-plus' } },
          { event: 'delta', data: { content: '部分回答' } },
          { event: 'error', data: { code: 50200, message: '模型调用失败，请稍后重试。' } },
        ]),
      })
    },
  })
  await page.locator('.chat-composer textarea').fill('会中断的问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-message')).toHaveCount(4)
  await expect(page.locator('.chat-message.assistant').last()).toContainText('模型调用失败')
})

test('start.userMessageId 与 done.content 驱动编辑重发', async ({ page }) => {
  const state = await openChat(page, {
    chat: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse([
        { event: 'start', data: { messageId: 99, userMessageId: 77, sessionId: 1, model: 'qwen-plus' } },
        { event: 'delta', data: { content: '流式文本' } },
        { event: 'done', data: { messageId: 99, status: 'success', model: 'qwen-plus', promptTokens: 1, completionTokens: 2, latencyMs: 5, refused: false, content: '最终落库内容\n\n免责声明' } },
      ]),
    }),
    edit: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse([
        { event: 'start', data: { messageId: 100, userMessageId: 77, sessionId: 1, model: 'qwen-plus' } },
        { event: 'delta', data: { content: '编辑中' } },
        { event: 'done', data: { messageId: 100, status: 'success', model: 'qwen-plus', promptTokens: 2, completionTokens: 3, latencyMs: 6, refused: false, content: '编辑后的最终回答' } },
      ]),
    }),
  })
  await page.locator('.chat-composer textarea').fill('新问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-message.assistant').last()).toContainText('最终落库内容')
  await expect(page.locator('.chat-message.assistant').last()).not.toContainText('流式文本')
  const lastUser = page.locator('.chat-message.user').last()
  await expect(lastUser).toContainText('新问题')
  await lastUser.getByRole('button', { name: '编辑重发' }).click()
  const box = page.locator('.el-message-box')
  await box.locator('textarea').fill('编辑后的新问题')
  await box.getByRole('button', { name: '保存并重新生成' }).click()
  await expect(page.locator('.chat-message.user').last()).toContainText('编辑后的新问题')
  await expect(page.locator('.chat-message.assistant').last()).toContainText('编辑后的最终回答')
  expect(state.editBody).toMatchObject({ messageId: 77, content: '编辑后的新问题' })
})

test('action_proposal 渲染确认卡片并执行确认接口', async ({ page }) => {
  const state = await openChat(page, {
    chat: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse([
        { event: 'start', data: { messageId: 60, userMessageId: 59, sessionId: 1, model: 'qwen-plus' } },
        { event: 'tool_call', data: { name: 'proposeCreateAppointment', status: 'start', args: { project: '艾灸调理' } } },
        { event: 'tool_call', data: { name: 'proposeCreateAppointment', status: 'done', durationMs: 12, summary: '已生成待确认提案' } },
        { event: 'action_proposal', data: { actionId: 12, actionType: 'CREATE_APPOINTMENT', title: '新增预约', fields: [{ label: '会员', value: '李明' }, { label: '预约项目', value: '艾灸调理' }], expiresAt: '2026-12-30T10:00:00' } },
        { event: 'delta', data: { content: '已生成预约提案' } },
        { event: 'done', data: { messageId: 60, status: 'success', model: 'qwen-plus', promptTokens: 5, completionTokens: 5, latencyMs: 20, refused: false, content: '已生成预约提案' } },
      ]),
    }),
  })
  await page.locator('.chat-composer textarea').fill('帮我预约')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  const card = page.locator('.action-card')
  await expect(card).toContainText('新增预约')
  await expect(card).toContainText('李明')
  await card.getByRole('button', { name: '确认执行' }).click()
  await expect(card.getByText('已执行')).toBeVisible()
  expect(state.confirmCount).toBe(1)
})

function proposalFrames() {
  return [
    { event: 'start', data: { messageId: 60, userMessageId: 59, sessionId: 1, model: 'qwen-plus' } },
    { event: 'action_proposal', data: { actionId: 12, actionType: 'CREATE_APPOINTMENT', title: '新增预约', fields: [{ label: '会员', value: '李明' }], expiresAt: '2026-12-30T10:00:00' } },
    { event: 'delta', data: { content: '已生成预约提案' } },
    { event: 'done', data: { messageId: 60, status: 'success', model: 'qwen-plus', promptTokens: 5, completionTokens: 5, latencyMs: 20, refused: false, content: '已生成预约提案' } },
  ]
}

test('SSE 正常 EOF 未收到终态时标记已停止并重新加载消息', async ({ page }) => {
  await openChat(page, {
    chat: ({ route, state }) => {
      state.messages = [
        ...state.messages,
        message(50, 'user', '断流问题'),
        message(51, 'assistant', '部分回答', { status: 'aborted' }),
      ]
      return route.fulfill({
        status: 200,
        headers: sseHeaders,
        body: sse([
          { event: 'start', data: { messageId: 51, userMessageId: 50, sessionId: 1, model: 'qwen-plus' } },
          { event: 'delta', data: { content: '部分回答' } },
        ]),
      })
    },
  })
  await page.locator('.chat-composer textarea').fill('断流问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-message')).toHaveCount(4)
  const lastAssistant = page.locator('.chat-message.assistant').last()
  await expect(lastAssistant).toContainText('已停止生成')
  await expect(lastAssistant).toContainText('部分回答')
})

test('SSE 建连前 429 复用统一错误处理并回滚乐观消息', async ({ page }) => {
  await openChat(page, {
    chat: ({ route }) => route.fulfill({
      status: 429,
      json: { code: 42900, message: '请求过于频繁，请稍后再试' },
    }),
  })
  const input = page.locator('.chat-composer textarea')
  await input.fill('限流问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-composer-error')).toContainText('请求过于频繁，请稍后再试')
  await expect(page.locator('.el-message')).toContainText('请求过于频繁，请稍后再试')
  await expect(page.locator('.chat-message')).toHaveCount(2)
  await expect(input).toHaveValue('限流问题')
})

test('历史上翻加载更早消息并去重前插', async ({ page }) => {
  await openChat(page, {
    messages: ({ route, request }) => {
      const pageNumber = Number(new URL(request.url()).searchParams.get('page') || 1)
      const list = pageNumber === 1
        ? [message(100, 'user', '最近的问题'), message(101, 'assistant', '最近的回答')]
        : [
          message(1, 'user', '更早的问题'),
          message(2, 'assistant', '更早的回答'),
          message(100, 'user', '最近的问题'),
        ]
      return route.fulfill({
        json: { code: 0, data: { list, total: 51, page: pageNumber, size: 50 } },
      })
    },
  })
  const moreButton = page.getByRole('button', { name: '加载更早消息' })
  await expect(moreButton).toBeVisible()
  await moreButton.click()
  await expect(page.locator('.chat-message')).toHaveCount(4)
  await expect(page.locator('.chat-message').first()).toContainText('更早的问题')
  await expect(moreButton).toHaveCount(0)
})

test('归档会话禁用输入、编辑和重新生成', async ({ page }) => {
  await openChat(page, { session: { archived: 1 } })
  const input = page.locator('.chat-composer textarea')
  await expect(input).toBeDisabled()
  await expect(input).toHaveAttribute('placeholder', /会话已归档/)
  await expect(page.getByRole('button', { name: '发送' })).toBeDisabled()
  await expect(page.getByRole('button', { name: '编辑重发' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: '重新生成' })).toHaveCount(0)
})

test('确认提案返回 60002 时卡片同步为已处理并禁用按钮', async ({ page }) => {
  await openChat(page, {
    chat: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse(proposalFrames()),
    }),
    confirm: ({ route }) => route.fulfill({
      status: 409,
      json: { code: 60002, message: '待确认操作已处理' },
    }),
  })
  await page.locator('.chat-composer textarea').fill('帮我预约')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  const card = page.locator('.action-card')
  await card.getByRole('button', { name: '确认执行' }).click()
  await expect(card.getByText('已处理')).toBeVisible()
  await expect(card.getByRole('button', { name: '确认执行' })).toHaveCount(0)
  await expect(page.locator('.chat-proposal-result')).toContainText('待确认操作已处理')
})

test('确认提案执行失败时卡片更新为执行失败并展示错误信息', async ({ page }) => {
  await openChat(page, {
    chat: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse(proposalFrames()),
    }),
    confirm: ({ route }) => route.fulfill({
      status: 400,
      json: { code: 40001, message: '预约时间冲突' },
    }),
  })
  await page.locator('.chat-composer textarea').fill('帮我预约')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  const card = page.locator('.action-card')
  await card.getByRole('button', { name: '确认执行' }).click()
  await expect(card.getByText('执行失败')).toBeVisible()
  await expect(card.getByRole('button', { name: '确认执行' })).toHaveCount(0)
  await expect(page.locator('.chat-proposal-result')).toContainText('预约时间冲突')
})

async function useHangingChatStream(page, frames) {
  await page.evaluate((body) => {
    const original = window.fetch
    window.fetch = (input, init) => {
      const url = typeof input === 'string' ? input : input.url
      const method = (init?.method || 'GET').toUpperCase()
      if (method === 'POST' && url.includes('/api/sessions/1/chat')) {
        const encoder = new TextEncoder()
        const stream = new ReadableStream({
          start(controller) {
            controller.enqueue(encoder.encode(body))
          },
        })
        return Promise.resolve(new Response(stream, {
          status: 200,
          headers: { 'content-type': 'text/event-stream; charset=utf-8' },
        }))
      }
      return original(input, init)
    }
  }, sse(frames))
}

async function expectComposerIdle(page) {
  await expect(page.locator('.chat-composer button[aria-label="停止生成"]')).toHaveCount(0)
  await expect(page.locator('.chat-composer button[aria-label="发送"]')).toBeVisible()
  await expect(page.locator('.chat-composer textarea')).toBeEnabled()
}

test('收到 done 后即使连接未关闭也立即结束生成态', async ({ page }) => {
  await openChat(page)
  await useHangingChatStream(page, [
    { event: 'start', data: { messageId: 99, userMessageId: 77, sessionId: 1, model: 'qwen-plus' } },
    { event: 'delta', data: { content: '流式文本' } },
    { event: 'done', data: { messageId: 99, status: 'success', model: 'qwen-plus', promptTokens: 1, completionTokens: 2, latencyMs: 5, refused: false, content: '最终落库内容' } },
  ])
  await page.locator('.chat-composer textarea').fill('会成功的问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-message.assistant').last()).toContainText('最终落库内容')
  await expectComposerIdle(page)
})

test('收到 error 后即使连接未关闭也立即结束生成态并提示错误', async ({ page }) => {
  await openChat(page)
  await useHangingChatStream(page, [
    { event: 'start', data: { messageId: 99, userMessageId: 77, sessionId: 1, model: 'qwen-plus' } },
    { event: 'delta', data: { content: '部分回答' } },
    { event: 'error', data: { code: 50200, message: '模型调用失败，请稍后重试。' } },
  ])
  await page.locator('.chat-composer textarea').fill('会失败的问题')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page.locator('.chat-message.assistant').last()).toContainText('模型调用失败')
  await expectComposerIdle(page)
})

test('从其他模块返回 AI 对话时恢复原会话且不新建会话', async ({ page }) => {
  let created = 0
  page.on('request', (request) => {
    const path = new URL(request.url()).pathname
    if (request.method() === 'POST' && path === '/api/sessions') created += 1
  })
  await openChat(page)
  await expect(page).toHaveURL(/\/chat\/1$/)
  await page.locator('.app-nav-item:visible', { hasText: '预约管理' }).click()
  await expect(page).toHaveURL(/\/appointments$/)
  await page.locator('.app-nav-item:visible', { hasText: 'AI 对话' }).click()
  await expect(page).toHaveURL(/\/chat\/1$/)
  await expect(page.locator('.chat-message')).toHaveCount(2)
  expect(created).toBe(0)
})

test('首次进入无会话时不新建会话，发送首条消息才创建', async ({ page }) => {
  const state = await openChat(page, {
    sessions: ({ route }) => route.fulfill({
      json: { code: 0, data: { list: [], total: 0, page: 1, size: 50 } },
    }),
    initialMessages: [],
    chat: ({ route }) => route.fulfill({
      status: 200,
      headers: sseHeaders,
      body: sse([
        { event: 'start', data: { messageId: 20, userMessageId: 19, sessionId: 2, model: 'qwen-plus' } },
        { event: 'delta', data: { content: '新会话回答' } },
        { event: 'done', data: { messageId: 20, status: 'success', model: 'qwen-plus', promptTokens: 1, completionTokens: 2, latencyMs: 5, refused: false, content: '新会话回答' } },
      ]),
    }),
  })
  await expect(page).toHaveURL(/\/chat$/)
  await expect(page.locator('.chat-welcome')).toBeVisible()
  expect(state.createdSessions).toBe(0)
  await page.locator('.chat-composer textarea').fill('你好')
  await page.locator('.chat-composer button[aria-label="发送"]').click()
  await expect(page).toHaveURL(/\/chat\/2$/)
  await expect(page.locator('.chat-message.assistant').last()).toContainText('新会话回答')
  expect(state.createdSessions).toBe(1)
})