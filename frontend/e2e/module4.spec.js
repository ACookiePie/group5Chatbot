import { test, expect } from '@playwright/test'

test.beforeEach(async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem('token', 'fixture'))
  let settings = { theme: 'system', active: '', services: [] }
  await page.route('**/api/**', route => {
    const request = route.request()
    const path = new URL(request.url()).pathname
    if (!path.startsWith('/api/')) return route.continue()
    if (request.method() === 'PUT') {
      const body = request.postDataJSON()
      settings = path === '/api/settings/theme' ? { ...settings, theme: body.theme } : body
    }
    const data = {
      '/api/user/me': { username: 'tester', role: 'admin' },
      '/api/settings': settings,
      '/api/settings/theme': settings,
      '/api/models': { models: [] },
      '/api/admin/knowledge': [],
      '/api/usage/summary': { tokens: 20, calls: 1, successes: 1, byModel: [{ model: 'fixture', tokens: 20 }] },
      '/api/usage/logs': { list: [{ model: 'fixture', createTime: '2025-01-01T00:01:02', requestType: 'chat', status: 'success' }], page: 1, total: 1 },
    }[path]
    return route.fulfill({ json: { code: 0, data } })
  })
})

test('theme persists and follows OS', async ({ page }) => {
  await page.emulateMedia({ colorScheme: 'light' })
  await page.goto('/settings')
  const html = page.locator('html')
  await page.getByText('深色', { exact: true }).click()
  await expect(html).toHaveClass(/dark/)
  await page.reload()
  await expect(page.getByText('跟随系统')).toBeVisible()
  await expect(html).toHaveClass(/dark/)
  await page.getByText('跟随系统').click()
  await expect(html).not.toHaveClass(/dark/)
  await page.emulateMedia({ colorScheme: 'dark' })
  await expect(html).toHaveClass(/dark/)
})

test('CSV validates headers and missing values', async ({ page }) => {
  await page.goto('/knowledge')
  const upload = text => page.locator('input[type=file]').setInputFiles({
    name: 'test.csv', mimeType: 'text/csv', buffer: Buffer.from(text)
  })
  await upload('bad,header\na,b')
  await expect(page.getByText(/请检查 CSV/)).toBeVisible()
  await upload('名称,别名,分类,性味,归经,功效,注意事项,禁忌,出处,标签\n样例,,补虚药,,,,,,,')
  await expect(page.getByText('缺少名称或出处')).toBeVisible()
})

test('usage keeps local time', async ({ page }) => {
  await page.goto('/usage')
  await expect(page.getByText('2025-01-01 00:01:02')).toBeVisible()
  await expect(page.locator('.ring')).toBeVisible()
})

test('retired models do not prevent changing another service', async ({ page }) => {
  const settings = { active: 'old', theme: 'system', services: [
    { id: 'old', name: 'Offline', model: 'gone', models: ['gone'], enabled: true, baseUrl: 'https://old.invalid' },
    { id: 'new', name: 'Online', model: 'live', models: ['live'], enabled: true, baseUrl: 'https://new.invalid' },
  ] }
  await page.route('**/api/models', route => route.fulfill({ json: { code: 0, data: { models: [{ name: 'live' }] } } }))
  await page.route('**/api/settings', route => route.fulfill({ json: { code: 0,
    data: route.request().method() === 'PUT' ? route.request().postDataJSON() : settings } }))
  await page.goto('/settings')
  await expect(page.getByText(/无可用模型的服务已停用/)).toBeVisible()
  const update = page.waitForRequest(r => r.url().endsWith('/api/settings') && r.method() === 'PUT')
  await page.locator('article').filter({ hasText: 'Online' }).locator('.el-switch').click()
  const body = (await update).postDataJSON()
  expect(body.active).toBe('')
  expect(body.services[0]).toMatchObject({ enabled: false, models: [] })
  expect(body.services[1]).toMatchObject({ enabled: false, models: ['live'] })
})
