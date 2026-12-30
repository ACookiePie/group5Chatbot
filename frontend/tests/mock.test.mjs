import test from 'node:test'
import assert from 'node:assert/strict'
import { mockAdapter } from '../src/mock/index.js'

async function call(method, url, { headers = {}, data } = {}) {
  const adapter = mockAdapter({ method, url, headers, data })
  assert.ok(adapter, `mock route missing: ${method.toUpperCase()} ${url}`)
  const response = await adapter()
  return response.data
}

test('mock announcements matches docs/api.md array and ISO local time shape', async () => {
  const body = await call('get', '/announcements')
  assert.equal(body.code, 0)
  assert.ok(Array.isArray(body.data))
  assert.ok(body.data.length > 0)
  const [item] = body.data
  assert.equal(typeof item.pinned, 'boolean')
  assert.match(item.startTime, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/)
  assert.match(item.endTime, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/)
})

test('mock login, token restore and settings round-trip', async () => {
  const bad = await call('post', '/auth/login', {
    data: JSON.stringify({ username: 'admin', password: 'Wrong@12345' }),
  })
  assert.equal(bad.code, 40100)

  const login = await call('post', '/auth/login', {
    data: JSON.stringify({ username: 'admin', password: 'admin123' }),
  })
  assert.equal(login.code, 0)
  assert.equal(login.data.tokenType, 'Bearer')
  assert.equal(login.data.user.role, 'admin')
  assert.equal(login.data.user.password, undefined)

  const headers = { Authorization: `Bearer ${login.data.token}` }
  const me = await call('get', '/user/me', { headers })
  assert.equal(me.code, 0)
  assert.equal(me.data.username, 'admin')

  const settings = await call('get', '/settings', { headers })
  assert.equal(settings.code, 0)
  assert.ok(Array.isArray(settings.data.services))

  const theme = await call('put', '/settings/theme', {
    headers,
    data: JSON.stringify({ theme: 'dark' }),
  })
  assert.equal(theme.data.theme, 'dark')

  const saved = await call('put', '/settings', {
    headers,
    data: JSON.stringify({
      theme: 'dark',
      active: 'svc-1',
      services: [
        {
          id: 'svc-1',
          name: '示例服务',
          baseUrl: 'https://api.example.com',
          enabled: true,
          key: 'secret-key-1234',
          model: 'qwen-plus',
          models: ['qwen-plus'],
          options: { 'qwen-plus': { alias: '', params: {} } },
        },
      ],
    }),
  })
  assert.equal(saved.code, 0)
  assert.equal(saved.data.services[0].key, '')
  assert.match(saved.data.services[0].mask, /1234$/)
})
