import { expect, test } from '@playwright/test'

async function login(page, username, password) {
  await page.goto('/login')
  await page.getByPlaceholder('请输入用户名').fill(username)
  await page.getByPlaceholder('请输入密码').fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
}

test('管理员登录、筛选并完成会员档案增删改', async ({ page }) => {
  await page.goto('/members')
  await expect(page).toHaveURL(/\/login\?redirect=\/members$/)

  await page.getByPlaceholder('请输入用户名').fill('admin')
  await page.getByPlaceholder('请输入密码').fill('Admin@12345')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page).toHaveURL(/\/members$/)
  await expect(page.getByRole('heading', { name: '会员档案', level: 1 })).toBeVisible()
  await expect(page.locator('.table-summary')).toContainText('共 3 条')

  await page.getByPlaceholder('搜索会员编号、名称、电话或关注项').fill('青禾')
  await page.getByRole('button', { name: '查询', exact: true }).click()
  await expect(page.locator('.table-summary')).toContainText('共 1 条')
  await expect(page.locator('.member-table tbody')).toContainText('青禾')

  await page.getByRole('button', { name: '重置', exact: true }).click()
  await expect(page.locator('.table-summary')).toContainText('共 3 条')

  await page.getByRole('button', { name: '新建档案', exact: true }).click()
  const dialog = page.locator('.el-dialog').filter({ hasText: '新建会员档案' })
  await dialog.getByPlaceholder('请输入名称').fill('测试会员')
  await dialog.getByPlaceholder('选填', { exact: true }).fill('13900002222')
  await dialog.getByRole('button', { name: '创建档案', exact: true }).click()
  await expect(page.getByText('会员档案已创建')).toBeVisible()

  let row = page.locator('.member-table tbody tr').filter({ hasText: '测试会员' })
  await expect(row).toHaveCount(1)
  await row.getByRole('button', { name: '编辑', exact: true }).click()

  const editDialog = page.locator('.el-dialog').filter({ hasText: '编辑会员档案' })
  await editDialog.getByPlaceholder('请输入名称').fill('测试会员更新')
  await editDialog.locator('.el-radio-button').filter({ hasText: '停用' }).click()
  await editDialog.getByRole('button', { name: '保存修改', exact: true }).click()
  await expect(page.getByText('会员档案已更新')).toBeVisible()
  row = page.locator('.member-table tbody tr').filter({ hasText: '测试会员更新' })
  await expect(row).toHaveCount(1)
  await expect(row).toContainText('停用')

  await row.getByRole('button', { name: '删除', exact: true }).click()
  const messageBox = page.locator('.el-message-box')
  await expect(messageBox).toContainText('测试会员更新')
  await messageBox.getByRole('button', { name: '删除', exact: true }).click()
  await expect(page.getByText('会员档案已删除')).toBeVisible()
  await expect(page.locator('.member-table tbody tr').filter({ hasText: '测试会员更新' })).toHaveCount(0)
})

test('普通会员访问控制、档案保存、资料更新和退出登录', async ({ page }) => {
  await login(page, 'member', 'Member@12345')
  await expect(page).toHaveURL(/\/my-member$/)
  await expect(page.getByRole('heading', { name: '我的档案', level: 1 })).toBeVisible()
  await expect(page.locator('.member-no')).toHaveText(/^M\d{14}$/)

  await page.goto('/members')
  await expect(page).toHaveURL(/\/my-member$/)

  await page.getByPlaceholder('可记录内容偏好等补充说明').fill('偏好温和的四季调养与睡眠内容')
  await page.getByRole('button', { name: '保存档案', exact: true }).click()
  await expect(page.getByText('会员档案已保存')).toBeVisible()

  await page.getByRole('button', { name: '账户设置', exact: true }).click()
  await expect(page).toHaveURL(/\/account$/)
  await expect(page.getByRole('heading', { name: '账户设置', level: 1 })).toBeVisible()
  await page.getByPlaceholder('2-30 个字符').fill('青禾会员')
  await page.getByRole('button', { name: '保存资料', exact: true }).click()
  await expect(page.getByText('个人资料已更新')).toBeVisible()

  await page.getByRole('button', { name: '退出登录', exact: true }).click()
  const messageBox = page.locator('.el-message-box')
  await messageBox.getByRole('button', { name: '退出', exact: true }).click()
  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('heading', { name: '欢迎回来' })).toBeVisible()
})

test('新用户注册后自动进入本人会员档案', async ({ page }) => {
  const suffix = Date.now().toString().slice(-8)
  await page.goto('/register')
  await page.getByPlaceholder('4-32 位字母、数字或下划线').fill(`herbal_${suffix}`)
  await page.getByPlaceholder('如何称呼你').fill('新会员')
  await page.getByPlaceholder('至少 8 位，包含字母和数字').fill('Herbal123')
  await page.getByPlaceholder('再次输入密码').fill('Herbal123')
  await page.getByRole('button', { name: '创建账户', exact: true }).click()
  await expect(page).toHaveURL(/\/my-member$/)
  await expect(page.getByRole('heading', { name: '我的档案', level: 1 })).toBeVisible()
  await expect(page.getByPlaceholder('请输入名称')).toHaveValue('新会员')
  await expect(page.locator('.member-no')).toHaveText(/^M\d{14}$/)
})

test('移动端登录后导航可用且页面无横向溢出', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await login(page, 'member', 'Member@12345')
  await expect(page).toHaveURL(/\/my-member$/)
  await expect(page.locator('.mobile-header')).toBeVisible()
  await page.getByRole('button', { name: '打开导航', exact: true }).click()
  await expect(page.locator('.el-drawer')).toBeVisible()
  await page.locator('.el-drawer').getByRole('button', { name: '账户设置', exact: true }).click()
  await expect(page).toHaveURL(/\/account$/)
  await expect(page.getByRole('heading', { name: '账户设置', level: 1 })).toBeVisible()
  const dimensions = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth,
  }))
  expect(dimensions.scrollWidth).toBeLessThanOrEqual(dimensions.clientWidth)
})

test('管理员删除绑定档案后会员可以重新建立档案', async ({ browser }) => {
  const suffix = Date.now().toString().slice(-8)
  const username = `rebind_${suffix}`
  const nickname = `重建${suffix.slice(-4)}`
  const baseURL = 'http://127.0.0.1:5173'

  const userContext = await browser.newContext({ baseURL })
  const userPage = await userContext.newPage()
  await userPage.goto('/register')
  await userPage.getByPlaceholder('4-32 位字母、数字或下划线').fill(username)
  await userPage.getByPlaceholder('如何称呼你').fill(nickname)
  await userPage.getByPlaceholder('至少 8 位，包含字母和数字').fill('Herbal123')
  await userPage.getByPlaceholder('再次输入密码').fill('Herbal123')
  await userPage.getByRole('button', { name: '创建账户', exact: true }).click()
  await userPage.waitForURL('**/my-member')
  const firstMemberNo = await userPage.locator('.member-no').innerText()

  const adminContext = await browser.newContext({ baseURL })
  const adminPage = await adminContext.newPage()
  await login(adminPage, 'admin', 'Admin@12345')
  await adminPage.waitForURL('**/members')
  await adminPage.getByPlaceholder('搜索会员编号、名称、电话或关注项').fill(nickname)
  await adminPage.getByRole('button', { name: '查询', exact: true }).click()
  const row = adminPage.locator('.member-table tbody tr').filter({ hasText: nickname })
  await expect(row).toHaveCount(1)
  await row.getByRole('button', { name: '删除', exact: true }).click()
  await adminPage.locator('.el-message-box').getByRole('button', { name: '删除', exact: true }).click()
  await expect(adminPage.getByText('会员档案已删除')).toBeVisible()

  await userPage.goto('/my-member')
  await expect(userPage.locator('.member-no')).toHaveText(/^M\d{14}$/)
  await expect(userPage.locator('.member-no')).not.toHaveText(firstMemberNo)
  await expect(userPage.getByPlaceholder('请输入名称')).toHaveValue(nickname)

  await userContext.close()
  await adminContext.close()
})
