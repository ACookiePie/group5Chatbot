<script setup>
import { computed, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Box,
  Collection,
  DataAnalysis,
  Document,
  Menu,
  Setting,
  SwitchButton,
  Timer,
  User,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { avatarInitial } from '@/utils/format'
import { ROLE_LABELS } from '@/utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileOpen = ref(false)

const navItems = computed(() => {
  const items = []
  if (auth.isAdmin) {
    items.push({ path: '/members', label: '会员档案', icon: Collection })
    items.push({ path: '/admin/users', label: '用户管理', icon: User })
    items.push({ path: '/admin/stats', label: '统计概览', icon: DataAnalysis })
    items.push({ path: '/admin/config', label: '平台配置', icon: Setting })
    items.push({ path: '/admin/audit', label: '审计日志', icon: Document })
    items.push({ path: '/admin/rate-limit', label: '限流配置', icon: Timer })
  }
  items.push({ path: '/inventory', label: '库存管理', icon: Box })
  items.push({ path: '/account', label: '账户设置', icon: Setting })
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
    <aside class="sidebar desktop-sidebar">
      <button class="brand" type="button" aria-label="返回首页" @click="go(auth.isAdmin ? '/members' : '/account')">
        <span class="brand-seal">问</span>
        <span class="brand-copy">
          <strong>中医药知识问答</strong>
          <small>会员中心</small>
        </span>
      </button>

      <div class="nav-label">工作台</div>
      <nav class="nav-list" aria-label="主导航">
        <button
          v-for="item in navItems"
          :key="item.path"
          type="button"
          class="nav-item"
          :class="{ active: route.path === item.path }"
          @click="go(item.path)"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="sidebar-spacer"></div>

      <div class="user-block">
        <div class="user-avatar">{{ initial }}</div>
        <div class="user-copy">
          <strong>{{ auth.displayName }}</strong>
          <span>{{ roleLabel }}</span>
        </div>
        <el-tooltip content="退出登录" placement="top">
          <button class="logout-button" type="button" aria-label="退出登录" @click="logout">
            <el-icon><SwitchButton /></el-icon>
          </button>
        </el-tooltip>
      </div>
    </aside>

    <div class="workspace">
      <header class="mobile-header">
        <button class="menu-button" type="button" aria-label="打开导航" @click="mobileOpen = true">
          <el-icon><Menu /></el-icon>
        </button>
        <div class="mobile-title">
          <span class="brand-seal">问</span>
          <strong>{{ route.meta.title || '会员中心' }}</strong>
        </div>
        <div class="user-avatar small">{{ initial }}</div>
      </header>

      <main class="workspace-main">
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
      <div class="drawer-content">
        <button class="brand" type="button" @click="go(auth.isAdmin ? '/members' : '/account')">
          <span class="brand-seal">问</span>
          <span class="brand-copy">
            <strong>中医药知识问答</strong>
            <small>会员中心</small>
          </span>
        </button>
        <div class="nav-label">工作台</div>
        <nav class="nav-list" aria-label="移动端主导航">
          <button
            v-for="item in navItems"
            :key="item.path"
            type="button"
            class="nav-item"
            :class="{ active: route.path === item.path }"
            @click="go(item.path)"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </button>
        </nav>
        <div class="sidebar-spacer"></div>
        <div class="user-block">
          <div class="user-avatar">{{ initial }}</div>
          <div class="user-copy">
            <strong>{{ auth.displayName }}</strong>
            <span>{{ roleLabel }}</span>
          </div>
          <button class="logout-button" type="button" aria-label="退出登录" @click="logout">
            <el-icon><SwitchButton /></el-icon>
          </button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.app-shell {
  display: grid;
  min-height: 100vh;
  grid-template-columns: 248px minmax(0, 1fr);
  background: var(--paper);
}

.sidebar,
.drawer-content {
  display: flex;
  flex-direction: column;
  background: var(--sidebar);
  color: var(--on-brand);
}

.sidebar {
  position: sticky;
  top: 0;
  height: 100vh;
  padding: 28px 18px 20px;
  border-right: 1px solid var(--sidebar-faint-border);
}

.brand {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 11px;
  padding: 0 6px;
  color: var(--on-brand);
  background: transparent;
  border: 0;
  cursor: pointer;
  text-align: left;
}

.brand-seal {
  display: inline-grid;
  width: 38px;
  height: 38px;
  flex: 0 0 auto;
  place-items: center;
  color: var(--on-brand);
  background: var(--accent);
  border: 1px solid var(--brand-border);
  border-radius: 4px;
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
}

.brand-copy {
  min-width: 0;
}

.brand-copy strong,
.brand-copy small {
  display: block;
}

.brand-copy strong {
  overflow: hidden;
  font-family: var(--font-serif);
  font-size: 16px;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.brand-copy small {
  margin-top: 3px;
  color: var(--sidebar-muted);
  font-size: 11px;
  letter-spacing: 0.15em;
}

.nav-label {
  margin: 40px 10px 10px;
  color: var(--sidebar-label);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.nav-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.nav-item {
  position: relative;
  display: flex;
  width: 100%;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  color: var(--sidebar-text);
  background: transparent;
  border: 0;
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  transition: background-color 160ms ease, color 160ms ease;
}

.nav-item:hover {
  color: var(--on-brand);
  background: var(--sidebar-hover);
}

.nav-item.active {
  color: var(--on-brand);
  background: var(--sidebar-active);
}

.nav-item.active::before {
  position: absolute;
  top: 9px;
  bottom: 9px;
  left: 0;
  width: 3px;
  background: var(--accent-strong);
  border-radius: 0 2px 2px 0;
  content: "";
}

.nav-item .el-icon {
  font-size: 18px;
}

.sidebar-spacer {
  flex: 1;
}

.user-block {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 8px 0;
  border-top: 1px solid var(--sidebar-border);
}

.user-avatar {
  display: grid;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  place-items: center;
  color: var(--on-brand);
  background: var(--avatar-bg);
  border: 1px solid var(--sidebar-avatar-border);
  border-radius: 50%;
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
}

.user-avatar.small {
  width: 32px;
  height: 32px;
  font-size: 14px;
}

.user-copy {
  min-width: 0;
  flex: 1;
}

.user-copy strong,
.user-copy span {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-copy strong {
  font-size: 13px;
}

.user-copy span {
  margin-top: 2px;
  color: var(--sidebar-muted);
  font-size: 11px;
}

.logout-button,
.menu-button {
  display: inline-grid;
  width: 34px;
  height: 34px;
  place-items: center;
  color: inherit;
  background: transparent;
  border: 0;
  border-radius: 6px;
  cursor: pointer;
}

.logout-button {
  color: var(--sidebar-icon-muted);
}

.logout-button:hover {
  color: var(--on-brand);
  background: var(--sidebar-faint-border);
}

.workspace {
  min-width: 0;
}

.workspace-main {
  min-height: 100vh;
}

.mobile-header {
  display: none;
}

.drawer-content {
  min-height: 100%;
  padding: 26px 18px 20px;
}

@media (max-width: 900px) {
  .app-shell {
    display: block;
  }

  .desktop-sidebar {
    display: none;
  }

  .mobile-header {
    position: sticky;
    z-index: 20;
    top: 0;
    display: grid;
    height: 58px;
    align-items: center;
    padding: 0 14px;
    background: var(--surface);
    border-bottom: 1px solid var(--line);
    grid-template-columns: 38px 1fr 38px;
  }

  .menu-button {
    color: var(--ink);
  }

  .menu-button:hover {
    background: var(--surface-soft);
  }

  .mobile-title {
    display: flex;
    min-width: 0;
    align-items: center;
    justify-content: center;
    gap: 8px;
  }

  .mobile-title .brand-seal {
    width: 28px;
    height: 28px;
    font-size: 16px;
  }

  .mobile-title strong {
    overflow: hidden;
    font-family: var(--font-serif);
    font-size: 16px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .workspace-main {
    min-height: calc(100vh - 58px);
  }
}
</style>
