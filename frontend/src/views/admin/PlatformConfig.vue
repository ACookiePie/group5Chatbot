<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowDown, ArrowRight, Delete, Plus, Refresh } from '@element-plus/icons-vue'
import {
  fetchPlatformModels,
  getPlatformConfig,
  updatePlatformConfig,
} from '@/api/admin/config'

const loading = ref(false)
const saving = ref(false)
const fetching = ref(false)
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
let modelKey = 0
const contextPresets = [32768, 65536, 131072, 200000]
const maxTokenPresets = [1024, 4096, 8192, 16384]
const reasoningLevels = [
  { value: null, label: '未设置' },
  { value: 'off', label: '关闭' },
  { value: 'minimal', label: '最低' },
  { value: 'low', label: '低' },
  { value: 'medium', label: '中' },
  { value: 'high', label: '高' },
  { value: 'xhigh', label: '超高' },
  { value: 'max', label: '最高' },
]
const enabledModels = computed(() =>
  configForm.models.filter(
    (item) => (item.name || '').trim() && item.enabled !== false,
  ),
)

function numberOrNull(value) {
  return typeof value === 'number' && Number.isFinite(value) ? value : null
}
function createModel(item = {}) {
  return {
    key: ++modelKey,
    open: false,
    name: item.name || '',
    label: item.label || '',
    alias: item.alias || '',
    enabled: item.enabled !== false,
    vision: Boolean(item.vision),
    tools: Boolean(item.tools),
    temperature: numberOrNull(item.temperature),
    maxTokens: numberOrNull(item.maxTokens),
    reasoningEffort: item.reasoningEffort || null,
    contextWindow: numberOrNull(item.contextWindow),
  }
}
function applyConfig(config) {
  configForm.defaultModel = config.defaultModel || ''
  configForm.models = (config.models || []).map((item) => createModel(item))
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
function ensureDefault() {
  if (!configForm.defaultModel) return
  const name = configForm.defaultModel.trim()
  if (!enabledModels.value.some((item) => item.name.trim() === name)) {
    configForm.defaultModel = ''
  }
}
function addModel() {
  const item = createModel({ enabled: true, tools: true })
  item.open = true
  configForm.models.push(item)
}
function removeModel(index) {
  configForm.models.splice(index, 1)
  ensureDefault()
}
function setReasoning(item, level) {
  if (level === null) {
    item.reasoningEffort = null
    return
  }
  item.reasoningEffort = item.reasoningEffort === level ? null : level
}
function setPreset(item, field, value) {
  item[field] = item[field] === value ? null : value
}
async function fetchModels() {
  if (fetching.value) return
  fetching.value = true
  try {
    const result = await fetchPlatformModels(
      configForm.platformBaseUrl.trim(),
      configForm.apiKey.trim(),
    )
    const names = (Array.isArray(result) ? result : [])
      .map((name) => (typeof name === 'string' ? name.trim() : ''))
      .filter(Boolean)
    if (!names.length) {
      ElMessage.warning('未拉取到模型')
      return
    }
    const existing = new Set(
      configForm.models.map((item) => item.name.trim()).filter(Boolean),
    )
    let added = 0
    for (const name of names) {
      if (existing.has(name)) continue
      existing.add(name)
      configForm.models.push(
        createModel({ name, label: name, enabled: true, tools: true }),
      )
      added += 1
    }
    ElMessage.success(
      added
        ? `已拉取 ${names.length} 个模型，新增 ${added} 个`
        : `已拉取 ${names.length} 个模型，没有新增`,
    )
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    fetching.value = false
  }
}
async function save() {
  const rows = configForm.models.map((item) => ({
    name: (item.name || '').trim(),
    label: (item.label || '').trim(),
    alias: (item.alias || '').trim(),
    enabled: item.enabled !== false,
    vision: Boolean(item.vision),
    tools: Boolean(item.tools),
    temperature: numberOrNull(item.temperature),
    maxTokens: numberOrNull(item.maxTokens),
    reasoningEffort: item.reasoningEffort || null,
    contextWindow: numberOrNull(item.contextWindow),
  }))
  const names = new Set()
  for (const row of rows) {
    if (!row.name || !row.label) {
      ElMessage.warning('请填写模型名和显示名')
      return
    }
    if (names.has(row.name)) {
      ElMessage.warning(`模型名不能重复：${row.name}`)
      return
    }
    names.add(row.name)
    if (
      row.contextWindow !== null &&
      row.maxTokens !== null &&
      row.maxTokens > row.contextWindow
    ) {
      ElMessage.warning(`${row.name} 的最大输出不能超过上下文窗口`)
      return
    }
  }
  const defaultModel = configForm.defaultModel.trim()
  if (
    defaultModel &&
    !rows.some((row) => row.enabled && row.name === defaultModel)
  ) {
    ElMessage.warning('平台默认模型必须在平台已启用的模型目录中')
    return
  }
  const payload = {
    defaultModel,
    models: rows,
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
          平台级配置：平台模型目录与参数、平台默认模型、注册开关、平台模型接入（Base URL /
          API Key）；Key 仅加密保存并脱敏回显。个人只可在「偏好设置」勾选平台已启用的模型，不能配置个人地址、密钥与参数。
        </p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :loading="saving" @click="save"
          >保存配置</el-button
        >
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
                <el-select
                  v-model="configForm.defaultModel"
                  class="full-width"
                  filterable
                  clearable
                  placeholder="选择平台已启用的模型"
                >
                  <el-option
                    v-for="model in enabledModels"
                    :key="model.name"
                    :label="`${model.alias || model.label || model.name}（${model.name}）`"
                    :value="model.name.trim()"
                  />
                </el-select>
                <div class="field-note">
                  平台默认模型只能从已启用的模型中选择。
                </div>
              </el-form-item>
              <el-form-item label="注册开关">
                <div class="field-stack">
                  <el-switch
                    v-model="configForm.registerEnabled"
                    active-text="开放注册"
                    inactive-text="关闭注册"
                  />
                  <div class="field-note">关闭后注册接口立即拒绝新用户注册。</div>
                </div>
              </el-form-item>
            </div>

            <div class="platform-model-editor service-editor">
              <section>
                <div class="bar">
                  <strong>平台可用模型目录</strong>
                  <el-button :icon="Plus" @click="addModel">添加模型</el-button>
                  <el-button
                    :icon="Refresh"
                    :loading="fetching"
                    @click="fetchModels"
                    >拉取模型列表</el-button
                  >
                </div>
                <p class="field-note">
                  在此维护模型显示别名、上下文窗口、最大输出、思考等级、温度与能力开关；停用的模型不会出现在用户可勾选列表和对话中。模型参数由平台统一维护，用户个人不能覆盖。
                </p>
                <div v-if="configForm.models.length" class="scroll">
                  <article v-for="(item, index) in configForm.models" :key="item.key">
                    <div class="heading">
                      <button
                        type="button"
                        class="title"
                        :aria-expanded="item.open"
                        @click="item.open = !item.open"
                      >
                        <el-icon
                          ><component
                            :is="item.open ? ArrowDown : ArrowRight"
                        /></el-icon>
                        {{ item.label || item.name || '未命名模型' }}
                        <small>{{ item.name || '填写模型名' }}</small>
                      </button>
                      <el-tag
                        v-if="item.enabled && configForm.defaultModel.trim() === item.name.trim()"
                        size="small"
                        >默认</el-tag
                      >
                      <el-switch
                        v-model="item.enabled"
                        :aria-label="'启用' + (item.label || item.name || '模型')"
                        @change="ensureDefault"
                      />
                      <el-button
                        link
                        type="danger"
                        :icon="Delete"
                        @click="removeModel(index)"
                        >删除</el-button
                      >
                    </div>
                    <div v-if="item.open" class="details">
                      <div class="numbers">
                        <div class="field">
                          <span>模型名 name</span>
                          <el-input
                            v-model="item.name"
                            maxlength="100"
                            placeholder="例如 qwen-plus"
                          />
                        </div>
                        <div class="field">
                          <span>显示名 label</span>
                          <el-input
                            v-model="item.label"
                            maxlength="100"
                            placeholder="例如 通义千问 Plus"
                          />
                        </div>
                        <div class="field">
                          <span>别名 alias</span>
                          <el-input
                            v-model="item.alias"
                            maxlength="64"
                            placeholder="可选，用于界面显示"
                          />
                        </div>
                      </div>
                      <div class="numbers">
                        <div class="field">
                          <span>上下文窗口</span>
                          <el-input-number
                            v-model="item.contextWindow"
                            :min="1"
                            :max="2000000"
                            :step="1024"
                            controls-position="right"
                            placeholder="默认"
                          />
                          <div class="chips">
                            <button
                              v-for="value in contextPresets"
                              :key="value"
                              type="button"
                              :class="{ on: item.contextWindow === value }"
                              @click="setPreset(item, 'contextWindow', value)"
                            >
                              {{ value >= 1000 ? `${value / 1024}K` : value }}
                            </button>
                          </div>
                        </div>
                        <div class="field">
                          <span>最大输出</span>
                          <el-input-number
                            v-model="item.maxTokens"
                            :min="1"
                            :max="32768"
                            :step="256"
                            controls-position="right"
                            placeholder="默认"
                          />
                          <div class="chips">
                            <button
                              v-for="value in maxTokenPresets"
                              :key="value"
                              type="button"
                              :class="{ on: item.maxTokens === value }"
                              @click="setPreset(item, 'maxTokens', value)"
                            >
                              {{ value }}
                            </button>
                          </div>
                        </div>
                      </div>
                      <div class="field">
                        <span>思考等级</span>
                        <div class="chips">
                          <button
                            v-for="level in reasoningLevels"
                            :key="level.label"
                            type="button"
                            :class="{ on: item.reasoningEffort === level.value }"
                            @click="setReasoning(item, level.value)"
                          >
                            {{ level.label }}
                          </button>
                        </div>
                      </div>
                      <div class="field">
                        <span>温度</span>
                        <div class="slider-row">
                          <el-slider
                            :model-value="item.temperature ?? 1"
                            :min="0"
                            :max="2"
                            :step="0.01"
                            :marks="{ 0: '0', 2: '2' }"
                            :show-tooltip="false"
                            class="temp-slider"
                            @update:model-value="item.temperature = $event"
                          />
                          <el-input-number
                            v-model="item.temperature"
                            class="temp-input"
                            :min="0"
                            :max="2"
                            :step="0.01"
                            :precision="2"
                            controls-position="right"
                            placeholder="默认"
                          />
                          <el-button size="small" @click="item.temperature = null"
                            >默认</el-button
                          >
                        </div>
                      </div>
                      <div class="abilities">
                        <el-switch v-model="item.vision" active-text="支持图片" />
                        <el-switch v-model="item.tools" active-text="支持工具" />
                      </div>
                    </div>
                  </article>
                </div>
                <EmptyState
                  v-else
                  text="暂无模型，点击上方“添加模型”或“拉取模型列表”"
                />
              </section>
            </div>
          </div>
        </section>

        <section class="panel section-gap">
          <div class="panel-header">
            <span class="panel-title">平台模型接入</span>
          </div>
          <div class="panel-body">
            <div class="form-grid-2">
              <el-form-item label="平台模型 base_url">
                <el-input
                  v-model="configForm.platformBaseUrl"
                  maxlength="500"
                  placeholder="例如 https://api.example.com/v1"
                />
                <div class="field-note">
                  留空清空；必须以 http:// 或 https:// 开头。所有对话统一使用平台接入配置。
                </div>
              </el-form-item>
              <el-form-item label="平台 API Key">
                <el-input
                  v-model="configForm.apiKey"
                  type="password"
                  show-password
                  maxlength="500"
                  :placeholder="
                    configMeta.apiKeyConfigured
                      ? '已配置，留空不修改'
                      : '尚未配置，输入新 Key'
                  "
                />
                <div class="field-note">
                  <span v-if="configMeta.apiKeyConfigured"
                    >当前 Key：{{ configMeta.apiKeyMasked || '****' }}（已加密保存）</span
                  >
                  <span v-else>尚未配置平台 API Key</span>
                </div>
              </el-form-item>
            </div>
            <el-form-item>
              <el-checkbox v-model="configForm.clearPlatformApiKey"
                >清空已保存的平台 API Key</el-checkbox
              >
            </el-form-item>
          </div>
        </section>

        <div class="form-actions">
          <el-button type="primary" :loading="saving" @click="save"
            >保存配置</el-button
          >
          <el-button @click="load">放弃修改</el-button>
        </div>
      </el-form>
    </template>
  </div>
</template>
