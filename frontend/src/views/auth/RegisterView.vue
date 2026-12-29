<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Lock, User } from '@element-plus/icons-vue'
import AuthShell from '@/components/AuthShell.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const serverError = ref('')

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
})

const validatePassword = (_rule, value, callback) => {
  if (!value) {
    callback(new Error('请设置密码'))
  } else if (value.length < 8 || value.length > 64) {
    callback(new Error('密码长度需为 8-64 位'))
  } else if (!/(?=.*[A-Za-z])(?=.*\d)/.test(value)) {
    callback(new Error('密码至少包含一个字母和一个数字'))
  } else {
    callback()
  }
}

const validateConfirm = (_rule, value, callback) => {
  if (!value) {
    callback(new Error('请再次输入密码'))
  } else if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_]{4,32}$/,
      message: '用户名需为 4-32 位字母、数字或下划线',
      trigger: 'blur',
    },
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 30, message: '昵称长度需为 2-30 个字符', trigger: 'blur' },
  ],
  password: [{ validator: validatePassword, trigger: 'blur' }],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }],
}

async function submit() {
  serverError.value = ''
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const user = await auth.register({
      username: form.username.trim(),
      nickname: form.nickname.trim(),
      password: form.password,
    })
    ElMessage.success(`账户已创建，欢迎你，${user.nickname}`)
    await router.replace('/my-member')
  } catch (error) {
    serverError.value = error.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell>
    <div class="auth-heading">
      <p class="auth-kicker">加入会员中心</p>
      <h2>创建账户</h2>
      <p>注册后会自动建立一份属于你的会员档案。</p>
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
      <div class="form-grid">
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="form.username"
            :prefix-icon="User"
            placeholder="4-32 位字母、数字或下划线"
            autocomplete="username"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input
            v-model="form.nickname"
            placeholder="如何称呼你"
            autocomplete="nickname"
            maxlength="30"
          />
        </el-form-item>
      </div>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          :prefix-icon="Lock"
          type="password"
          placeholder="至少 8 位，包含字母和数字"
          autocomplete="new-password"
          maxlength="64"
          show-password
        />
      </el-form-item>
      <el-form-item label="确认密码" prop="confirmPassword">
        <el-input
          v-model="form.confirmPassword"
          :prefix-icon="Lock"
          type="password"
          placeholder="再次输入密码"
          autocomplete="new-password"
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
        创建账户
        <el-icon v-if="!loading" class="el-icon--right"><ArrowRight /></el-icon>
      </el-button>
    </el-form>

    <p class="auth-switch">
      已有账户？
      <router-link :to="{ name: 'login' }">直接登录</router-link>
    </p>
  </AuthShell>
</template>

<style scoped>
.auth-heading {
  margin-bottom: 26px;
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

.form-grid {
  display: grid;
  gap: 0 14px;
  grid-template-columns: 1fr 1fr;
}

.auth-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.form-error {
  margin: -2px 0 14px;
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
  margin-top: 2px;
}

.auth-switch {
  margin-top: 20px;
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

@media (max-width: 460px) {
  .form-grid {
    display: block;
  }
}
</style>
