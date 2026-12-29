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
      {
        path: '',
        redirect: () => {
          const auth = useAuthStore()
          return auth.isAdmin ? '/members' : '/my-member'
        },
      },
      {
        path: 'members',
        name: 'members',
        component: () => import('@/views/member/AdminMembersView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true, title: '会员档案' },
      },
      {
        path: 'my-member',
        name: 'my-member',
        component: () => import('@/views/member/MyMemberView.vue'),
        meta: { requiresAuth: true, title: '我的档案' },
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
    path: '/:pathMatch(.*)*',
    redirect: '/',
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
  if (auth.token && !auth.initialized) {
    await auth.restore()
  } else if (!auth.initialized) {
    auth.initialized = true
  }

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return auth.isAdmin ? { name: 'members' } : { name: 'my-member' }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'my-member' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title
    ? `${to.meta.title} · 中医药知识问答`
    : '中医药知识问答 · 会员中心'
})

export default router
