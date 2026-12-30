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

const form = reactive({
  username: '',
  password: '',
})

// 登录仅校验必填：内置账号密码可能短于注册策略的最小长度，长度上限由输入框 maxlength 与后端校验
const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 32, message: '用户名长度为 4-32 位', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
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
      await router.replace(auth.isAdmin ? '/members' : '/account')
    }
  } catch (error) {
    serverError.value = error.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell class="login-view">
    <div class="auth-heading">
      <p class="auth-kicker">账户中心</p>
      <h2>欢迎回来</h2>
      <p>登录后管理账户；管理员可维护会员档案。</p>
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

      <el-button type="primary" size="large" class="submit-button" :loading="loading" @click="submit">
        登录
        <el-icon v-if="!loading" class="el-icon--right"><ArrowRight /></el-icon>
      </el-button>
    </el-form>

    <p class="auth-switch">
      还没有账户？
      <router-link :to="{ name: 'register' }">创建账户</router-link>
    </p>
  </AuthShell>
</template>
