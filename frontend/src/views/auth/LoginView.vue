<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Lock, User } from '@element-plus/icons-vue'
import AuthShell from '@/components/AuthShell.vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const serverError = ref('')
const isDemo = import.meta.env.DEV

const form = reactive({
  username: '',
  password: '',
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 32, message: '用户名长度为 4-32 位', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度为 8-64 位', trigger: 'blur' },
  ],
}

async function submit() {
  serverError.value = ''
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const user = await auth.login({
      username: form.username.trim(),
      password: form.password,
    })
    ElMessage.success(`欢迎回来，${user.nickname}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const safeRedirect = redirect.startsWith('/') && !redirect.startsWith('//')
    if (safeRedirect) {
      await router.replace(redirect)
    } else {
      await router.replace(user.role === 'ADMIN' ? '/members' : '/my-member')
    }
  } catch (error) {
    serverError.value = error.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell>
    <div class="auth-heading">
      <p class="auth-kicker">会员中心</p>
      <h2>欢迎回来</h2>
      <p>登录后管理账户与会员档案。</p>
    </div>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      size="large"
      class="auth-form"
      @submit.prevent="submit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          :prefix-icon="User"
          placeholder="请输入用户名"
          autocomplete="username"
          maxlength="32"
          clearable
        />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          :prefix-icon="Lock"
          type="password"
          placeholder="请输入密码"
          autocomplete="current-password"
          maxlength="64"
          show-password
          @keyup.enter="submit"
        />
      </el-form-item>

      <div v-if="serverError" class="form-error" role="alert">{{ serverError }}</div>

      <el-button
        type="primary"
        size="large"
        class="submit-button"
        :loading="loading"
        @click="submit"
      >
        登录
        <el-icon v-if="!loading" class="el-icon--right"><ArrowRight /></el-icon>
      </el-button>
    </el-form>

    <p class="auth-switch">
      还没有账户？
      <router-link :to="{ name: 'register' }">创建账户</router-link>
    </p>

    <div v-if="isDemo" class="demo-accounts">
      <span>本地演示账号</span>
      <code>admin / Admin@12345</code>
      <code>member / Member@12345</code>
    </div>
  </AuthShell>
</template>

<style scoped>
.auth-heading {
  margin-bottom: 30px;
}

.auth-kicker {
  margin-bottom: 8px;
  color: var(--accent);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.auth-heading h2 {
  color: var(--ink);
  font-family: var(--font-serif);
  font-size: 34px;
  line-height: 1.25;
  letter-spacing: 0;
}

.auth-heading > p:last-child {
  margin-top: 9px;
  color: var(--muted);
  line-height: 1.7;
}

.auth-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.form-error {
  margin: -4px 0 16px;
  padding: 10px 12px;
  color: var(--danger);
  background: #fbefed;
  border: 1px solid #edcbc7;
  border-radius: 6px;
  font-size: 13px;
}

.submit-button {
  width: 100%;
  min-height: 46px;
  margin-top: 4px;
}

.auth-switch {
  margin-top: 22px;
  color: var(--muted);
  text-align: center;
}

.auth-switch a {
  margin-left: 4px;
  color: var(--primary);
  font-weight: 700;
}

.auth-switch a:hover {
  color: var(--accent);
}

.demo-accounts {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 24px;
  padding: 12px 14px;
  color: var(--muted);
  background: var(--surface-soft);
  border: 1px dashed var(--line-strong);
  border-radius: 6px;
  font-size: 12px;
}

.demo-accounts span {
  width: 100%;
  color: var(--ink-soft);
  font-weight: 700;
}

.demo-accounts code {
  color: var(--primary-dark);
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 11px;
}
</style>
