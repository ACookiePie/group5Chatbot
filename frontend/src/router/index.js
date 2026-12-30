import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { guestOnly: true, title: '登录' },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { guestOnly: true, title: '注册' },
  },
  {
    path: '/',
    component: () => import('@/layouts/AppLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      { path: 'settings', component: () => import('@/views/profile/Settings.vue'), meta: { title: '偏好设置' } },
      { path: 'usage', component: () => import('@/views/profile/Usage.vue'), meta: { title: '项目用量' } },
      { path: 'knowledge', component: () => import('@/views/knowledge/Catalog.vue'), meta: { title: '中药知识库' } },
      { path: 'announcements', component: () => import('@/views/knowledge/Catalog.vue'), meta: { title: '门店公告' } },
      {
        path: '',
        name: 'home',
        component: { render: () => null },
      },
      {
        path: 'chat',
        name: 'chat',
        component: () => import('@/views/chat/ChatView.vue'),
        meta: { requiresAuth: true, title: 'AI 对话' },
      },
      {
        path: 'chat/:sessionId',
        name: 'chat-session',
        component: () => import('@/views/chat/ChatView.vue'),
        meta: { requiresAuth: true, title: 'AI 对话' },
      },
      {
        path: 'members',
        name: 'members',
        component: () => import('@/views/member/AdminMembersView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '会员档案' },
      },
      {
        path: 'inventory',
        name: 'inventory',
        component: () => import('@/views/biz/InventoryList.vue'),
        meta: { requiresAuth: true, title: '库存管理' },
      },
      {
        path: 'appointments',
        name: 'appointments',
        component: () => import('@/views/biz/AppointmentList.vue'),
        meta: { requiresAuth: true, title: '预约管理' },
      },
      {
        path: 'service-orders',
        name: 'service-orders',
        component: () => import('@/views/biz/ServiceOrderList.vue'),
        meta: { requiresAuth: true, title: '服务单管理' },
      },
      {
        path: 'admin/users',
        name: 'admin-users',
        component: () => import('@/views/admin/UserList.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '用户管理' },
      },
      {
        path: 'admin/stats',
        name: 'admin-stats',
        component: () => import('@/views/admin/Stats.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '统计概览' },
      },
      {
        path: 'admin/config',
        name: 'admin-config',
        component: () => import('@/views/admin/PlatformConfig.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '平台配置' },
      },
      {
        path: 'admin/audit',
        name: 'admin-audit',
        component: () => import('@/views/admin/AuditLog.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '审计日志' },
      },
      {
        path: 'admin/rate-limit',
        name: 'admin-rate-limit',
        component: () => import('@/views/admin/RateLimit.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '限流配置' },
      },
      {
        path: 'account',
        name: 'account',
        component: () => import('@/views/account/AccountView.vue'),
        meta: { requiresAuth: true, title: '账户设置' },
      },
    ],
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('@/views/error/Forbidden.vue'),
    meta: { title: '无权限访问' },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/error/NotFound.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (auth.token && (!auth.initialized || (!auth.user && auth.restoreError))) {
    await auth.restore()
  } else if (!auth.initialized) {
    auth.initialized = true
  }

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'home') {
    return auth.isAdmin ? { name: 'members' } : { name: 'account' }
  }
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return auth.isAdmin ? { name: 'members' } : { name: 'account' }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'forbidden' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title
    ? `${to.meta.title} · 中医药知识问答`
    : '中医药知识问答 · 账户与会员中心'
})

export default router
