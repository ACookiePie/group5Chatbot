<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Delete, Plus, Refresh } from '@element-plus/icons-vue'
import { getPlatformConfig, updatePlatformConfig } from '@/api/admin/config'

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const configMeta = reactive({
  apiKeyConfigured: false,
  apiKeyMasked: '',
})
const configForm = reactive({
  defaultModel: '',
  models: [],
  registerEnabled: true,
  platformBaseUrl: '',
  apiKey: '',
  clearPlatformApiKey: false,
})

function applyConfig(config) {
  configForm.defaultModel = config.defaultModel || ''
  configForm.models = (config.models || []).map((item) => ({
    name: item.name || '',
    label: item.label || '',
    vision: Boolean(item.vision),
    tools: Boolean(item.tools),
  }))
  configForm.registerEnabled = Boolean(config.registerEnabled)
  configForm.platformBaseUrl = config.platformBaseUrl || ''
  configForm.apiKey = ''
  configForm.clearPlatformApiKey = false
  configMeta.apiKeyConfigured = Boolean(config.platformApiKeyConfigured)
  configMeta.apiKeyMasked = config.platformApiKeyMasked || ''
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const config = await getPlatformConfig()
    applyConfig(config)
  } catch (error) {
    loadError.value = error.message || '平台配置加载失败'
  } finally {
    loading.value = false
  }
}

function addModel() {
  configForm.models.push({ name: '', label: '', vision: false, tools: true })
}

function removeModel(index) {
  configForm.models.splice(index, 1)
}

async function save() {
  const names = configForm.models.map((item) => (item.name || '').trim()).filter(Boolean)
  if (configForm.defaultModel && names.length && !names.includes(configForm.defaultModel.trim())) {
    ElMessage.warning('平台默认模型必须在平台可用模型目录中')
    return
  }
  const payload = {
    defaultModel: configForm.defaultModel.trim(),
    models: configForm.models.map((item) => ({
      name: (item.name || '').trim(),
      label: (item.label || '').trim(),
      vision: Boolean(item.vision),
      tools: Boolean(item.tools),
    })),
    registerEnabled: configForm.registerEnabled,
    platformBaseUrl: configForm.platformBaseUrl.trim(),
  }
  if (configForm.clearPlatformApiKey) {
    payload.clearPlatformApiKey = true
  } else if (configForm.apiKey.trim()) {
    payload.apiKey = configForm.apiKey.trim()
  }
  saving.value = true
  try {
    const config = await updatePlatformConfig(payload)
    applyConfig(config)
    ElMessage.success('平台配置已保存')
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">管理后台</div>
        <h1 class="page-title">平台配置</h1>
        <p class="page-description">
          平台级配置：平台可用模型目录、平台默认模型、注册开关、平台模型接入（Base URL / API Key）；Key 仅加密保存并脱敏回显。个人密钥、个人服务的模型与参数由用户在「偏好设置」自行维护，不在此处配置。
        </p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
      </div>
    </div>

    <ErrorState v-if="loadError" :text="loadError" @retry="load" />
    <template v-else>
      <el-form label-position="top" @submit.prevent="save">
        <section class="panel">
          <div class="panel-header">
            <span class="panel-title">平台模型目录与注册</span>
          </div>
          <div class="panel-body">
            <div class="form-grid-2">
              <el-form-item label="平台默认模型">
                <el-select v-model="configForm.defaultModel" class="full-width" filterable allow-create placeholder="选择或输入模型名">
                  <el-option
                    v-for="model in configForm.models.filter((item) => item.name.trim())"
                    :key="model.name"
                    :label="`${model.label || model.name}（${model.name}）`"
                    :value="model.name.trim()"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="注册开关">
                <el-switch
                  v-model="configForm.registerEnabled"
                  active-text="开放注册"
                  inactive-text="关闭注册"
                />
                <div class="field-note">关闭后注册接口立即拒绝新用户注册。</div>
              </el-form-item>
            </div>

            <el-form-item label="平台可用模型目录">
              <div class="full-width">
                <el-table :data="configForm.models" row-key="name" border>
                  <el-table-column label="模型名 name" min-width="150">
                    <template #default="{ row }">
                      <el-input v-model="row.name" maxlength="100" placeholder="例如 qwen-plus" />
                    </template>
                  </el-table-column>
                  <el-table-column label="显示名 label" min-width="150">
                    <template #default="{ row }">
                      <el-input v-model="row.label" maxlength="100" placeholder="例如 通义千问 Plus" />
                    </template>
                  </el-table-column>
                  <el-table-column label="支持图片" width="100">
                    <template #default="{ row }">
                      <el-switch v-model="row.vision" />
                    </template>
                  </el-table-column>
                  <el-table-column label="支持工具" width="100">
                    <template #default="{ row }">
                      <el-switch v-model="row.tools" />
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="90">
                    <template #default="{ $index }">
                      <el-button link type="danger" :icon="Delete" @click="removeModel($index)">删除</el-button>
                    </template>
                  </el-table-column>
                  <template #empty><EmptyState text="暂无模型，点击下方按钮添加" /></template>
                </el-table>
                <div class="field-note">
                  用户只能在「偏好设置」中从该目录勾选模型，不能在此编辑个人服务的密钥与参数。
                </div>
                <div class="form-actions">
                  <el-button :icon="Plus" @click="addModel">添加模型</el-button>
                </div>
              </div>
            </el-form-item>
          </div>
        </section>

        <section class="panel section-gap">
          <div class="panel-header">
            <span class="panel-title">平台模型接入</span>
          </div>
          <div class="panel-body">
            <div class="form-grid-2">
              <el-form-item label="平台模型 base_url">
                <el-input v-model="configForm.platformBaseUrl" maxlength="500" placeholder="例如 https://api.example.com/v1" />
                <div class="field-note">留空清空；必须以 http:// 或 https:// 开头。未配置个人服务时使用。</div>
              </el-form-item>
              <el-form-item label="平台 API Key">
                <el-input
                  v-model="configForm.apiKey"
                  type="password"
                  show-password
                  maxlength="500"
                  :placeholder="configMeta.apiKeyConfigured ? '已配置，留空不修改' : '尚未配置，输入新 Key'"
                />
                <div class="field-note">
                  <span v-if="configMeta.apiKeyConfigured">当前 Key：{{ configMeta.apiKeyMasked || '****' }}（已加密保存，未配置个人服务时使用）</span>
                  <span v-else>尚未配置平台 API Key（未配置个人服务时使用）</span>
                </div>
              </el-form-item>
            </div>
            <el-form-item>
              <el-checkbox v-model="configForm.clearPlatformApiKey">清空已保存的平台 API Key</el-checkbox>
            </el-form-item>
          </div>
        </section>

        <div class="form-actions">
          <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
          <el-button @click="load">放弃修改</el-button>
        </div>
      </el-form>
    </template>
  </div>
</template>
