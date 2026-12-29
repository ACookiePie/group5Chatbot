<script setup>
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Check, Key, User } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { avatarInitial, formatDateTime } from '@/utils/format'
import { ROLE_LABELS } from '@/utils/labels'

const router = useRouter()
const auth = useAuthStore()

const profileRef = ref()
const passwordRef = ref()
const savingProfile = ref(false)
const savingPassword = ref(false)
const avatarFailed = ref(false)

const profileForm = reactive({
  nickname: auth.user?.nickname || '',
  avatarUrl: auth.user?.avatarUrl || '',
})

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const profileRules = {
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 30, message: '昵称长度为 2-30 个字符', trigger: 'blur' },
  ],
  avatarUrl: [
    {
      pattern: /^((https?:\/\/|\/)\S*)?$/,
      message: '请输入 http(s) 地址或以 / 开头的站内路径',
      trigger: 'blur',
    },
  ],
}

watch(
  () => profileForm.avatarUrl,
  () => {
    avatarFailed.value = false
  },
)

const validateNewPassword = (_rule, value, callback) => {
  if (!value) {
    callback(new Error('请输入新密码'))
  } else if (value.length < 8 || value.length > 64) {
    callback(new Error('新密码长度需为 8-64 位'))
  } else if (!/(?=.*[A-Za-z])(?=.*\d)/.test(value)) {
    callback(new Error('新密码至少包含一个字母和一个数字'))
  } else if (value === passwordForm.oldPassword) {
    callback(new Error('新密码不能与原密码相同'))
  } else {
    callback()
  }
}

const validateConfirm = (_rule, value, callback) => {
  if (!value) {
    callback(new Error('请再次输入新密码'))
  } else if (value !== passwordForm.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
  } else {
    callback()
  }
}

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [{ validator: validateNewPassword, trigger: 'blur' }],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }],
}

async function saveProfile() {
  const valid = await profileRef.value.validate().catch(() => false)
  if (!valid) return
  savingProfile.value = true
  try {
    await auth.updateProfile({
      nickname: profileForm.nickname.trim(),
      avatarUrl: profileForm.avatarUrl.trim(),
    })
    ElMessage.success('个人资料已更新')
  } catch (error) {
    ElMessage.error(error.message || '保存失败，请稍后重试')
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  const valid = await passwordRef.value.validate().catch(() => false)
  if (!valid) return
  savingPassword.value = true
  try {
    await auth.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    ElMessage.success('密码已修改，请使用新密码重新登录')
    await router.replace({ name: 'login' })
  } catch (error) {
    ElMessage.error(error.message || '密码修改失败，请稍后重试')
  } finally {
    savingPassword.value = false
  }
}
</script>

<template>
  <div class="page account-page">
    <header class="page-header">
      <div>
        <p class="page-kicker">登录与安全</p>
        <h1 class="page-title">账户设置</h1>
        <p class="page-description">管理公开显示的个人资料，并定期更新登录密码。</p>
      </div>
    </header>

    <div class="account-grid">
      <section class="panel">
        <div class="panel-header">
          <div class="panel-heading">
            <span class="section-icon"><el-icon><User /></el-icon></span>
            <div>
              <h2 class="panel-title">个人资料</h2>
              <p>用于页面内的称呼与头像展示。</p>
            </div>
          </div>
        </div>
        <div class="panel-body">
          <div class="account-identity">
            <div class="avatar-preview">
              <img
                v-if="profileForm.avatarUrl && !avatarFailed"
                :src="profileForm.avatarUrl"
                alt="头像预览"
                @error="avatarFailed = true"
              />
              <span>{{ avatarInitial(profileForm.nickname || auth.displayName) }}</span>
            </div>
            <div>
              <strong>{{ auth.user?.username }}</strong>
              <p>{{ ROLE_LABELS[auth.user?.role] }} · 注册于 {{ formatDateTime(auth.user?.createdAt) }}</p>
            </div>
          </div>

          <hr class="subtle-divider" />

          <el-form
            ref="profileRef"
            :model="profileForm"
            :rules="profileRules"
            label-position="top"
            @submit.prevent="saveProfile"
          >
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="profileForm.nickname" maxlength="30" placeholder="2-30 个字符" />
            </el-form-item>
            <el-form-item label="头像地址" prop="avatarUrl">
              <el-input
                v-model="profileForm.avatarUrl"
                maxlength="500"
                placeholder="选填，支持 http(s) 地址或站内 / 路径"
              />
            </el-form-item>
            <div class="form-actions">
              <el-button
                type="primary"
                :icon="Check"
                :loading="savingProfile"
                @click="saveProfile"
              >
                保存资料
              </el-button>
            </div>
          </el-form>
        </div>
      </section>

      <section class="panel">
        <div class="panel-header">
          <div class="panel-heading">
            <span class="section-icon"><el-icon><Key /></el-icon></span>
            <div>
              <h2 class="panel-title">修改密码</h2>
              <p>修改后全部已登录设备需重新登录。</p>
            </div>
          </div>
        </div>
        <div class="panel-body">
          <el-form
            ref="passwordRef"
            :model="passwordForm"
            :rules="passwordRules"
            label-position="top"
            @submit.prevent="savePassword"
          >
            <el-form-item label="原密码" prop="oldPassword">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                autocomplete="current-password"
                maxlength="64"
                show-password
                placeholder="请输入当前密码"
              />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                autocomplete="new-password"
                maxlength="64"
                show-password
                placeholder="至少 8 位，包含字母和数字"
              />
            </el-form-item>
            <el-form-item label="确认新密码" prop="confirmPassword">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                autocomplete="new-password"
                maxlength="64"
                show-password
                placeholder="再次输入新密码"
                @keyup.enter="savePassword"
              />
            </el-form-item>
            <div class="form-actions">
              <el-button
                type="primary"
                :icon="Key"
                :loading="savingPassword"
                @click="savePassword"
              >
                更新密码
              </el-button>
            </div>
          </el-form>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.account-page {
  max-width: 1180px;
}

.account-grid {
  display: grid;
  align-items: start;
  gap: 22px;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
}

.panel-heading {
  display: flex;
  align-items: center;
  gap: 12px;
}

.section-icon {
  display: inline-grid;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  place-items: center;
  color: var(--primary);
  background: var(--primary-pale);
  border-radius: 6px;
  font-size: 18px;
}

.panel-heading p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 12px;
}

.account-identity {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar-preview {
  position: relative;
  display: grid;
  width: 56px;
  height: 56px;
  flex: 0 0 auto;
  place-items: center;
  overflow: hidden;
  color: #fff;
  background: var(--primary);
  border-radius: 50%;
  font-family: var(--font-serif);
  font-size: 22px;
  font-weight: 700;
}

.avatar-preview img {
  position: absolute;
  z-index: 1;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.account-identity strong {
  font-size: 16px;
}

.account-identity p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 12px;
}

@media (max-width: 960px) {
  .account-grid {
    grid-template-columns: 1fr;
  }
}
</style>
