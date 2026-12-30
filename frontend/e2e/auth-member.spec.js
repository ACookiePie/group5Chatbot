import { expect, test } from '@playwright/test'

async function login(page, username, password) {
  await page.goto('/login')
  await page.getByPlaceholder('请输入用户名').fill(username)
  await page.getByPlaceholder('请输入密码').fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
}

test('管理员登录、筛选并完成会员档案增删改与手机号复用', async ({ page }) => {
  const phone = `139${Date.now().toString().slice(-8)}`
  await page.goto('/members')
  await expect(page).toHaveURL(/\/login\?redirect=\/members$/)
  await expect(page.getByText('本地演示管理员')).toHaveCount(0)
  await expect(page.locator('body')).not.toContainText('Admin@12345')

  await page.getByPlaceholder('请输入用户名').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('Wrong@12345')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page.locator('.form-error')).toContainText('用户名或密码错误')
  await expect(page).toHaveURL(/\/login\?redirect=\/members$/)

  await page.getByPlaceholder('请输入密码').fill('admin123')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).toHaveURL(/\/members$/)
  await expect(page.getByRole('heading', { name: '会员档案', level: 1 })).toBeVisible()
  await page.goto('/')
  await expect(page).toHaveURL(/\/members$/)
  await expect(page.locator('.member-table tbody tr').filter({ hasText: '张伟' })).toHaveCount(1)

  await page.getByPlaceholder('搜索姓名、手机号、标签或备注').fill('张伟')
  await page.getByRole('button', { name: '查询', exact: true }).click()
  await expect(page.locator('.table-summary')).toContainText('共 1 条')
  await expect(page.locator('.member-table tbody')).toContainText('张伟')

  await page.getByRole('button', { name: '重置', exact: true }).click()
  await expect(page.locator('.member-table tbody tr').filter({ hasText: '张伟' })).toHaveCount(1)

  await page.getByRole('button', { name: '新建档案', exact: true }).click()
  let dialog = page.locator('.el-dialog').filter({ hasText: '新建会员档案' })
  await dialog.getByPlaceholder('请输入姓名').fill('测试会员')
  await dialog.getByPlaceholder('11 位手机号').fill(phone)
  await dialog.getByRole('button', { name: '创建档案', exact: true }).click()
  await expect(page.getByText('会员档案已创建')).toBeVisible()

  let row = page.locator('.member-table tbody tr').filter({ hasText: '测试会员' })
  await expect(row).toHaveCount(1)
  await row.getByRole('button', { name: '编辑', exact: true }).click()

  dialog = page.locator('.el-dialog').filter({ hasText: '编辑会员档案' })
  await dialog.getByPlaceholder('请输入姓名').fill('测试会员更新')
  await dialog.getByPlaceholder('选填，最多 500 个字符').fill('Playwright 自动化更新')
  await dialog.getByRole('button', { name: '保存修改', exact: true }).click()
  await expect(page.getByText('会员档案已更新')).toBeVisible()
  row = page.locator('.member-table tbody tr').filter({ hasText: '测试会员更新' })
  await expect(row).toHaveCount(1)
  await expect(row).toContainText('Playwright 自动化更新')

  await row.getByRole('button', { name: '删除', exact: true }).click()
  const messageBox = page.locator('.el-message-box')
  await expect(messageBox).toContainText('测试会员更新')
  await messageBox.getByRole('button', { name: '删除', exact: true }).click()
  await expect(page.getByText('会员档案已删除')).toBeVisible()
  await expect(page.locator('.member-table tbody tr').filter({ hasText: '测试会员更新' })).toHaveCount(0)

  await page.getByRole('button', { name: '新建档案', exact: true }).click()
  dialog = page.locator('.el-dialog').filter({ hasText: '新建会员档案' })
  await dialog.getByPlaceholder('请输入姓名').fill('手机号复用')
  await dialog.getByPlaceholder('11 位手机号').fill(phone)
  await dialog.getByRole('button', { name: '创建档案', exact: true }).click()
  await expect(page.getByText('会员档案已创建')).toBeVisible()
  const reusedRow = page.locator('.member-table tbody tr').filter({ hasText: '手机号复用' })
  await expect(reusedRow).toHaveCount(1)
  await reusedRow.getByRole('button', { name: '删除', exact: true }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '删除', exact: true }).click()
  await expect(reusedRow).toHaveCount(0)
})

test('会员编辑加载期间禁止并发切换并保持目标正确', async ({ page }) => {
  await login(page, 'admin', 'admin123')
  await expect(page).toHaveURL(/\/members$/)

  const firstRow = page.locator('.member-table tbody tr').filter({ hasText: '张伟' })
  const secondRow = page.locator('.member-table tbody tr').filter({ hasText: '李娜' })
  await expect(firstRow).toHaveCount(1)
  await expect(secondRow).toHaveCount(1)

  let releaseFirst
  const firstGate = new Promise((resolve) => {
    releaseFirst = resolve
  })
  let firstRequestSeen = false
  await page.route(/\/api\/admin\/members\/\d+$/, async (route) => {
    if (!firstRequestSeen) {
      firstRequestSeen = true
      await firstGate
    }
    await route.continue()
  })

  await firstRow.getByRole('button', { name: '编辑', exact: true }).click()
  await expect.poll(() => firstRequestSeen).toBe(true)
  await expect(secondRow.getByRole('button', { name: '编辑', exact: true })).toBeDisabled()

  releaseFirst()
  const dialog = page.locator('.el-dialog').filter({ hasText: '编辑会员档案' })
  const nameInput = dialog.getByPlaceholder('请输入姓名')
  await expect(dialog).toBeVisible()
  await expect(nameInput).toHaveValue('张伟')
  await dialog.getByRole('button', { name: '取消', exact: true }).click()
})

test('会员页深色模式表头使用深色背景', async ({ page }) => {
  await page.route('**/api/settings', (route) => route.fulfill({
    json: {
      code: 0,
      message: 'ok',
      data: { theme: 'dark', active: '', services: [] },
    },
  }))
  await login(page, 'admin', 'admin123')
  await expect(page).toHaveURL(/\/members$/)
  await expect(page.locator('html')).toHaveClass(/dark/)

  const headerCell = page.locator('.member-table th.el-table__cell').first()
  await expect(headerCell).toBeVisible()
  const backgroundColor = await headerCell.evaluate((element) => getComputedStyle(element).backgroundColor)
  expect(backgroundColor).toBe('rgb(34, 54, 47)')
})

test('普通用户注册后进入账户设置，不能访问管理员会员页，并可退出', async ({ page }) => {
  const suffix = Date.now().toString().slice(-8)
  await page.goto('/register')
  await page.getByPlaceholder('4-32 位字母、数字或下划线').fill(`herbal_${suffix}`)
  await page.getByPlaceholder('如何称呼你').fill('新会员')
  await page.getByPlaceholder('至少 8 位，包含字母和数字').fill('Herbal123')
  await page.getByPlaceholder('再次输入密码').fill('Herbal123')
  await page.getByRole('button', { name: '创建账户', exact: true }).click()
  await expect(page).toHaveURL(/\/account$/)
  await expect(page.getByRole('heading', { name: '账户设置', level: 1 })).toBeVisible()

  await page.goto('/members')
  await expect(page).toHaveURL(/\/403$/)
  await expect(page.getByRole('heading', { name: '无权限访问该页面' })).toBeVisible()
  await page.goto('/account')
  await expect(page).toHaveURL(/\/account$/)

  await page.getByPlaceholder('2-30 个字符').fill('改名会员')
  await page.getByRole('button', { name: '保存资料', exact: true }).click()
  await expect(page.getByText('个人资料已更新')).toBeVisible()

  await page.getByRole('button', { name: '退出登录', exact: true }).click()
  await page.locator('.el-message-box').getByRole('button', { name: '退出', exact: true }).click()
  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('heading', { name: '欢迎回来' })).toBeVisible()
})

test('移动端管理员页面导航可用且无横向溢出', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await login(page, 'admin', 'admin123')
  await expect(page).toHaveURL(/\/members$/)
  await expect(page.locator('.app-mobile-header')).toBeVisible()
  await expect(page.locator('.member-table tbody tr').filter({ hasText: '张伟' })).toHaveCount(1)
  const membersDimensions = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
  }))
  expect(membersDimensions.scrollWidth).toBeLessThanOrEqual(membersDimensions.clientWidth)

  await page.getByRole('button', { name: '打开导航', exact: true }).click()
  await expect(page.locator('.el-drawer')).toBeVisible()
  await page.locator('.el-drawer').getByRole('button', { name: '账户设置', exact: true }).click()
  await expect(page).toHaveURL(/\/account$/)
  await expect(page.getByRole('heading', { name: '账户设置', level: 1 })).toBeVisible()
  const accountDimensions = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
  }))
  expect(accountDimensions.scrollWidth).toBeLessThanOrEqual(accountDimensions.clientWidth)
})

test('内置短密码账号可通过登录页正常登录', async ({ page }) => {
  await login(page, 'wang', '123456')
  await expect(page).toHaveURL(/\/account$/)
  await expect(page.getByRole('heading', { name: '账户设置', level: 1 })).toBeVisible()
})
