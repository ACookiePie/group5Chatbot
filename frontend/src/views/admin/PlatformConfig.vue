<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowDown, ArrowRight, Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { fetchPlatformModels, getPlatformConfig, updatePlatformConfig } from '@/api/admin/config'

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const fetchLoading = ref(false)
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
    alias: item.alias || '',
    enabled: item.enabled !== false,
    temperature: item.temperature ?? null,
    maxTokens: item.maxTokens ?? null,
    reasoningEffort: item.reasoningEffort || '',
    contextWindow: item.contextWindow ?? null,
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
  configForm.models.push({
    name: '',
    label: '',
    vision: false,
    tools: true,
    alias: '',
    enabled: true,
    temperature: null,
    maxTokens: null,
    reasoningEffort: '',
    contextWindow: null,
  })
}

function removeModel(index) {
  configForm.models.splice(index, 1)
}

async function pullModels() {
  if (fetchLoading.value) return
  fetchLoading.value = true
  try {
    const names = await fetchPlatformModels({
      baseUrl: configForm.platformBaseUrl,
      apiKey: configForm.apiKey,
    })
    const existing = new Set(configForm.models.map((m) => (m.name || '').trim()))
    let added = 0
    for (const name of names || []) {
      if (!name || existing.has(name)) continue
      configForm.models.push({
        name,
        label: name,
        vision: false,
        tools: true,
        alias: '',
        enabled: true,
        temperature: null,
        maxTokens: null,
        reasoningEffort: '',
        contextWindow: null,
      })
      existing.add(name)
      added += 1
    }
    ElMessage.success(added ? "已添加 " + added + " 个模型" : "模型列表中已包含全部模型")
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    fetchLoading.value = false
  }
}

const modelQuery = ref("")
const expandedModel = ref(-1)
const levels = ["off", "minimal", "low", "medium", "high", "xhigh", "max"]
const limits = [
  { key: "contextWindow", label: "上下文窗口", max: 2147483647, values: [8192, 32768, 65536, 131072, 1048576] },
  { key: "maxTokens", label: "最大输出", max: 32768, values: [1024, 4096, 8192, 16384, 32768] },
]
const filteredModels = computed(() => {
  const q = modelQuery.value.trim().toLowerCase()
  return configForm.models
    .map((row, index) => ({ row, index }))
    .filter(({ row }) => !q || [row.name, row.label, row.alias].join(" ").toLowerCase().includes(q))
})
function levelValue(row) {
  return levels.includes(row.reasoningEffort) ? row.reasoningEffort : null
}
function setLevel(row, level) {
  row.reasoningEffort = level || ""
}

async function save() {
  const names = configForm.models
    .filter((item) => item.enabled !== false)
    .map((item) => (item.name || '').trim())
    .filter(Boolean)
  if (configForm.defaultModel && !names.includes(configForm.defaultModel.trim())) {
    ElMessage.warning('平台默认模型必须在已启用的模型目录中')
    return
  }
  const payload = {
    defaultModel: configForm.defaultModel.trim(),
    models: configForm.models.map((item) => ({
      name: (item.name || '').trim(),
      label: (item.label || '').trim(),
      vision: Boolean(item.vision),
      tools: Boolean(item.tools),
      alias: (item.alias || '').trim(),
      enabled: item.enabled !== false,
      temperature: item.temperature ?? null,
      maxTokens: item.maxTokens ?? null,
      reasoningEffort: item.reasoningEffort || null,
      contextWindow: item.contextWindow ?? null,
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
                    v-for="model in configForm.models.filter((item) => item.enabled !== false && item.name.trim())"
                    :key="model.name"
                    :label="`${model.label || model.name}（${model.name}）`"
                    :value="model.name.trim()"
                  />
                </el-select>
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

            <el-form-item label="平台可用模型目录">
              <div class="full-width service-editor platform-model-editor">
                <div class="bar">
                  <strong>平台模型目录 · {{ configForm.models.length }}</strong>
                  <el-input
                    v-model="modelQuery"
                    :prefix-icon="Search"
                    placeholder="搜索模型名、显示名或别名"
                    clearable
                  />
                  <el-button :icon="Refresh" :loading="fetchLoading" @click="pullModels">拉取模型列表</el-button>
                  <el-button :icon="Plus" @click="addModel">添加模型</el-button>
                </div>
                <div class="scroll">
                  <el-empty
                    v-if="!filteredModels.length"
                    :image-size="64"
                    description="暂无模型，点击上方按钮添加"
                  />
                  <article v-for="{ row, index } in filteredModels" :key="index">
                    <div class="heading">
                      <button
                        type="button"
                        class="title"
                        :aria-expanded="expandedModel === index"
                        @click="expandedModel = expandedModel === index ? -1 : index"
                      >
                        <el-icon><ArrowDown v-if="expandedModel === index" /><ArrowRight v-else /></el-icon>
                        {{ row.alias || row.label || row.name || "新模型" }}
                      </button>
                      <el-tag v-if="row.name && configForm.defaultModel === row.name" type="success">默认</el-tag>
                      <el-tag v-else-if="row.enabled === false" type="info">已停用</el-tag>
                      <el-switch
                        :model-value="row.enabled !== false"
                        :aria-label="'启用 ' + (row.label || row.name)"
                        @update:model-value="(v) => (row.enabled = v)"
                      />
                      <el-button
                        text
                        circle
                        :icon="Delete"
                        :aria-label="'删除 ' + (row.label || row.name || '模型')"
                        @click="removeModel(index)"
                      />
                    </div>
                    <div v-if="expandedModel === index" class="details">
                      <div class="credentials">
                        <label>模型名 name<el-input v-model="row.name" maxlength="100" placeholder="例如 qwen-plus" /></label>
                        <label>显示名 label<el-input v-model="row.label" maxlength="100" placeholder="例如 通义千问 Plus" /></label>
                        <label>别名<el-input v-model="row.alias" maxlength="64" placeholder="例如 日常问答" /></label>
                      </div>
                      <div class="numbers">
                        <div v-for="limit in limits" :key="limit.key" class="field">
                          <span>{{ limit.label }}</span>
                          <el-input-number
                            v-model="row[limit.key]"
                            :min="1"
                            :max="limit.max"
                            :precision="0"
                            :controls="false"
                            placeholder="默认"
                          />
                          <div class="chips">
                            <button
                              v-for="n in limit.values"
                              :key="n"
                              type="button"
                              :class="{ on: row[limit.key] === n }"
                              @click="row[limit.key] = n"
                            >
                              {{ n / 1024 }}K
                            </button>
                          </div>
                        </div>
                      </div>
                      <div class="field">
                        <span>思考等级</span>
                        <div class="chips" role="radiogroup" aria-label="思考等级">
                          <button
                            v-for="level in [null, ...levels]"
                            :key="level || 'auto'"
                            type="button"
                            role="radio"
                            :aria-checked="levelValue(row) === level"
                            :class="{ on: levelValue(row) === level }"
                            @click="setLevel(row, level)"
                          >
                            {{ level || "默认" }}
                          </button>
                        </div>
                      </div>
                      <div class="field">
                        <span>温度</span>
                        <div class="slider-row">
                          <el-slider
                            :model-value="row.temperature ?? 1"
                            :min="0"
                            :max="2"
                            :step="0.01"
                            :marks="{ 0: '0', 2: '2' }"
                            :show-tooltip="false"
                            @update:model-value="(v) => (row.temperature = v)"
                          />
                          <el-input-number
                            :model-value="row.temperature ?? 1"
                            class="temp-input"
                            :min="0"
                            :max="2"
                            :step="0.01"
                            :precision="2"
                            :controls="false"
                            placeholder="默认"
                            @update:model-value="(v) => (row.temperature = v)"
                          />
                          <el-button
                            v-if="row.temperature != null"
                            text
                            size="small"
                            @click="row.temperature = null"
                            >默认</el-button
                          >
                        </div>
                      </div>
                      <div class="abilities">
                        平台能力
                        <el-switch v-model="row.vision" active-text="支持图片" inactive-text="图片关闭" />
                        <el-switch v-model="row.tools" active-text="支持工具" inactive-text="工具关闭" />
                      </div>
                    </div>
                  </article>
                </div>
                <div class="field-note">
                  管理员在此维护模型目录与模型参数；用户只能在「偏好设置」中勾选已启用模型，不能编辑参数。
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
