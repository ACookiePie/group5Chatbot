<script setup>
import { computed, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Bell,
  Box,
  Calendar,
  ChatDotRound,
  Collection,
  DataAnalysis,
  DataLine,
  Document,
  Menu,
  Moon,
  Setting,
  Sunny,
  SwitchButton,
  Tickets,
  Timer,
  User,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useThemeStore } from '@/stores/theme'
import { avatarInitial } from '@/utils/format'
import { ROLE_LABELS } from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const theme = useThemeStore()
const mobileOpen = ref(false)
import { onMounted } from 'vue'
import { fetchSettings } from '@/stores/theme'
onMounted(() => fetchSettings().catch(() => null))

const navItems = computed(() => {
  const items = []
  items.push({ path: '/chat', label: 'AI 对话', icon: ChatDotRound })
  if (auth.isAdmin) {
    items.push({ path: '/members', label: '会员档案', icon: Collection })
    items.push({ path: '/admin/users', label: '用户管理', icon: User })
    items.push({ path: '/admin/stats', label: '统计概览', icon: DataAnalysis })
    items.push({ path: '/admin/config', label: '平台配置', icon: Setting })
    items.push({ path: '/admin/audit', label: '审计日志', icon: Document })
    items.push({ path: '/admin/rate-limit', label: '限流配置', icon: Timer })
  }
  items.push({ path: '/appointments', label: '预约管理', icon: Calendar })
  items.push({ path: '/service-orders', label: '服务单管理', icon: Tickets })
  items.push({ path: '/inventory', label: '库存管理', icon: Box })
  items.push({ path: '/account', label: '账户设置', icon: Setting })
  items.push(
    { path: '/knowledge', label: '中药知识库', icon: Collection },
    { path: '/announcements', label: '门店公告', icon: Bell },
    { path: '/usage', label: '项目用量', icon: DataLine },
    { path: '/settings', label: '偏好设置', icon: Setting },
  )
  return items
})

const roleLabel = computed(() => ROLE_LABELS[auth.user?.role] || '用户')
const initial = computed(() => avatarInitial(auth.displayName))

function go(path) {
  mobileOpen.value = false
  if (route.path !== path) {
    router.push(path)
  }
}

function isActive(path) {
  if (route.path === path) return true
  return path === '/chat' && route.path.startsWith('/chat/')
}

async function logout() {
  try {
    await ElMessageBox.confirm('退出后当前登录凭证会立即失效。', '退出登录', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await auth.logout()
    ElMessage.success('已退出登录')
  } catch {
    ElMessage.info('本地登录状态已清除')
  } finally {
    await router.replace({ name: 'login' })
  }
}
</script>

<template>
  <div class="app-shell">
    <aside class="app-sidebar app-desktop-sidebar">
      <button class="app-brand" type="button" aria-label="返回首页" @click="go(auth.isAdmin ? '/members' : '/account')">
        <span class="app-brand-seal">问</span>
        <span class="app-brand-copy">
          <strong>中医药知识问答</strong>
          <small>会员中心</small>
        </span>
      </button>

      <div class="app-nav-label">工作台</div>
      <nav class="app-nav-list" aria-label="主导航">
        <button
          v-for="item in navItems"
          :key="item.path"
          type="button"
          class="app-nav-item"
          :class="{ active: isActive(item.path) }"
          @click="go(item.path)"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <button
        class="app-nav-item theme-nav-item"
        type="button"
        :title="theme.state.dark ? '切换到日间模式' : '切换到夜间模式'"
        @click="theme.toggleTheme()"
      >
        <el-icon><Sunny v-if="theme.state.dark" /><Moon v-else /></el-icon>
        <span>{{ theme.state.dark ? '日间模式' : '夜间模式' }}</span>
      </button>

      <div class="app-sidebar-spacer"></div>

      <div class="app-user-block">
        <div class="app-user-avatar">{{ initial }}</div>
        <div class="app-user-copy">
          <strong>{{ auth.displayName }}</strong>
          <span>{{ roleLabel }}</span>
        </div>
        <el-tooltip content="退出登录" placement="top">
          <button class="app-logout-button" type="button" aria-label="退出登录" @click="logout">
            <el-icon><SwitchButton /></el-icon>
          </button>
        </el-tooltip>
      </div>
    </aside>

    <div class="app-workspace">
      <header class="app-mobile-header">
        <button class="app-menu-button" type="button" aria-label="打开导航" @click="mobileOpen = true">
          <el-icon><Menu /></el-icon>
        </button>
        <div class="app-mobile-title">
          <span class="app-brand-seal">问</span>
          <strong>{{ route.meta.title || '会员中心' }}</strong>
        </div>
        <div class="app-user-avatar app-user-avatar-small">{{ initial }}</div>
      </header>

      <main class="app-workspace-main">
        <RouterView />
      </main>
    </div>

    <el-drawer
      v-model="mobileOpen"
      direction="ltr"
      size="278px"
      :with-header="false"
      class="mobile-drawer"
    >
      <div class="app-drawer-content">
        <button class="app-brand" type="button" @click="go(auth.isAdmin ? '/members' : '/account')">
          <span class="app-brand-seal">问</span>
          <span class="app-brand-copy">
            <strong>中医药知识问答</strong>
            <small>会员中心</small>
          </span>
        </button>
        <div class="app-nav-label">工作台</div>
        <nav class="app-nav-list" aria-label="移动端主导航">
          <button
            v-for="item in navItems"
            :key="item.path"
            type="button"
            class="app-nav-item"
            :class="{ active: isActive(item.path) }"
            @click="go(item.path)"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </button>
        </nav>
        <button
          class="app-nav-item theme-nav-item"
          type="button"
          :title="theme.state.dark ? '切换到日间模式' : '切换到夜间模式'"
          @click="theme.toggleTheme()"
        >
          <el-icon><Sunny v-if="theme.state.dark" /><Moon v-else /></el-icon>
          <span>{{ theme.state.dark ? '日间模式' : '夜间模式' }}</span>
        </button>
        <div class="app-sidebar-spacer"></div>
        <div class="app-user-block">
          <div class="app-user-avatar">{{ initial }}</div>
          <div class="app-user-copy">
            <strong>{{ auth.displayName }}</strong>
            <span>{{ roleLabel }}</span>
          </div>
          <button class="app-logout-button" type="button" aria-label="退出登录" @click="logout">
            <el-icon><SwitchButton /></el-icon>
          </button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>
