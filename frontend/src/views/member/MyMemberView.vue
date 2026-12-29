<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Check, Refresh } from '@element-plus/icons-vue'
import { getMyMemberProfile, updateMyMemberProfile } from '@/api/member'
import { formatDateTime } from '@/utils/format'
import {
  CONSTITUTION_LABELS,
  CONSTITUTION_OPTIONS,
  FOCUS_AREA_SUGGESTIONS,
  GENDER_OPTIONS,
  MEMBER_STATUS_LABELS,
} from '@/utils/labels'

const loading = ref(true)
const saving = ref(false)
const loadError = ref('')
const profile = ref(null)
const formRef = ref()

const form = reactive({
  displayName: '',
  gender: 'UNSPECIFIED',
  phone: '',
  birthDate: '',
  constitutionType: 'UNKNOWN',
  focusAreas: [],
  remark: '',
})

const rules = {
  displayName: [
    { required: true, message: '请输入会员姓名或显示名称', trigger: 'blur' },
    { min: 2, max: 30, message: '显示名称长度为 2-30 个字符', trigger: 'blur' },
  ],
  phone: [
    {
      pattern: /^[0-9+\-\s]{6,20}$/,
      message: '联系电话格式不正确',
      trigger: 'blur',
    },
  ],
}

const constitutionHint = computed(() => {
  return CONSTITUTION_OPTIONS.find((item) => item.value === form.constitutionType)?.note || ''
})

function fillForm(data) {
  form.displayName = data.displayName || ''
  form.gender = data.gender || 'UNSPECIFIED'
  form.phone = data.phone || ''
  form.birthDate = data.birthDate || ''
  form.constitutionType = data.constitutionType || 'UNKNOWN'
  form.focusAreas = [...(data.focusAreas || [])]
  form.remark = data.remark || ''
}

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  try {
    profile.value = await getMyMemberProfile()
    fillForm(profile.value)
  } catch (error) {
    loadError.value = error.message || '会员档案加载失败'
  } finally {
    loading.value = false
  }
}

async function saveProfile() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    profile.value = await updateMyMemberProfile({
      displayName: form.displayName.trim(),
      gender: form.gender,
      phone: form.phone.trim(),
      birthDate: form.birthDate || null,
      constitutionType: form.constitutionType,
      focusAreas: form.focusAreas,
      remark: form.remark.trim(),
    })
    fillForm(profile.value)
    ElMessage.success('会员档案已保存')
  } catch (error) {
    ElMessage.error(error.message || '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

onMounted(loadProfile)
</script>

<template>
  <div class="page profile-page">
    <header class="page-header">
      <div>
        <p class="page-kicker">个人会员资料</p>
        <h1 class="page-title">我的档案</h1>
        <p class="page-description">
          维护基础信息与内容偏好，便于后续问答内容更贴合你的阅读兴趣。
        </p>
      </div>
    </header>

    <div v-if="loading" class="panel">
      <div class="panel-body loading-body">
        <el-skeleton :rows="7" animated />
      </div>
    </div>

    <div v-else-if="loadError" class="panel error-panel">
      <el-result icon="error" title="档案加载失败" :sub-title="loadError">
        <template #extra>
          <el-button type="primary" :icon="Refresh" @click="loadProfile">重新加载</el-button>
        </template>
      </el-result>
    </div>

    <section v-else class="panel profile-panel">
      <div class="panel-header profile-panel-header">
        <div class="identity">
          <span class="member-no">{{ profile?.memberNo }}</span>
          <el-tag
            :type="profile?.status === 'ACTIVE' ? 'success' : 'info'"
            effect="light"
            round
          >
            {{ MEMBER_STATUS_LABELS[profile?.status] || profile?.status }}
          </el-tag>
        </div>
        <span class="updated-at">最近更新 {{ formatDateTime(profile?.updatedAt) }}</span>
      </div>

      <div class="panel-body">
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="profile-form"
          @submit.prevent="saveProfile"
        >
          <div class="form-grid two-columns">
            <el-form-item label="姓名或显示名称" prop="displayName">
              <el-input v-model="form.displayName" maxlength="30" placeholder="请输入名称" />
            </el-form-item>
            <el-form-item label="性别">
              <el-select v-model="form.gender" class="full-width">
                <el-option
                  v-for="item in GENDER_OPTIONS"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </div>

          <div class="form-grid two-columns">
            <el-form-item label="联系电话" prop="phone">
              <el-input
                v-model="form.phone"
                maxlength="20"
                placeholder="选填"
                autocomplete="tel"
              />
            </el-form-item>
            <el-form-item label="出生日期">
              <el-date-picker
                v-model="form.birthDate"
                type="date"
                value-format="YYYY-MM-DD"
                format="YYYY-MM-DD"
                placeholder="选择日期"
                :disabled-date="(date) => date.getTime() > Date.now()"
                class="full-width"
              />
            </el-form-item>
          </div>

          <el-form-item label="体质倾向">
            <el-select
              v-model="form.constitutionType"
              class="full-width"
              placeholder="请选择"
            >
              <el-option
                v-for="item in CONSTITUTION_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              >
                <div class="constitution-option">
                  <span>{{ item.label }}</span>
                  <small>{{ item.note }}</small>
                </div>
              </el-option>
            </el-select>
            <p class="field-note">
              {{ constitutionHint }}。该信息仅用于内容偏好，不作为中医诊断或诊疗依据。
            </p>
          </el-form-item>

          <el-form-item label="调养关注">
            <el-select
              v-model="form.focusAreas"
              multiple
              filterable
              allow-create
              default-first-option
              :reserve-keyword="false"
              :multiple-limit="8"
              class="full-width"
              placeholder="选择或输入关注主题，最多 8 项"
            >
              <el-option
                v-for="item in FOCUS_AREA_SUGGESTIONS"
                :key="item"
                :label="item"
                :value="item"
              />
            </el-select>
            <p class="field-note">最多选择 8 项，每项不超过 20 个字符。</p>
          </el-form-item>

          <el-form-item label="备注">
            <el-input
              v-model="form.remark"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              resize="vertical"
              placeholder="可记录内容偏好等补充说明"
            />
          </el-form-item>

          <div class="form-actions">
            <el-button type="primary" :icon="Check" :loading="saving" @click="saveProfile">
              保存档案
            </el-button>
            <el-button :disabled="saving" @click="fillForm(profile)">重置修改</el-button>
          </div>
        </el-form>
      </div>
    </section>
  </div>
</template>

<style scoped>
.profile-page {
  max-width: 1080px;
}

.profile-panel {
  max-width: 900px;
}

.loading-body {
  padding-top: 30px;
}

.error-panel {
  max-width: 900px;
}

.profile-panel-header {
  align-items: center;
}

.identity {
  display: flex;
  align-items: center;
  gap: 10px;
}

.member-no {
  color: var(--ink);
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 13px;
  font-weight: 700;
}

.updated-at {
  color: var(--muted);
  font-size: 12px;
}

.form-grid {
  display: grid;
  gap: 0 20px;
}

.two-columns {
  grid-template-columns: 1fr 1fr;
}

.full-width {
  width: 100%;
}

.constitution-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.constitution-option small {
  color: var(--muted);
  font-size: 12px;
}

@media (max-width: 680px) {
  .profile-panel-header {
    align-items: flex-start;
    flex-direction: column;
  }

  .two-columns {
    display: block;
  }
}
</style>
