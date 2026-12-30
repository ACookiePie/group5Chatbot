<script setup>
import { ref, computed, onMounted } from 'vue'
import { Search, Setting } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ModelSelector from '@/components/ModelSelector.vue'
import { listModelCatalog } from '@/api/models'
import { fetchSettings, saveSettings, saveTheme } from '@/stores/theme'

const data = ref(null)
const models = ref([])
const chosen = ref([])
const defaultModel = ref('')
const search = ref('')
const saving = ref(false)
const failed = ref(false)
const pruneNotice = ref('')

const selectedChoices = computed(() =>
  models.value
    .filter((m) => chosen.value.includes(m.name))
    .map((m) => ({ ...m, label: m.alias || m.label || m.name })),
)
const visibleModels = computed(() => {
  const keyword = search.value.trim().toLowerCase()
  if (!keyword) return models.value
  return models.value.filter((m) =>
    [m.name, m.label, m.alias].some((value) =>
      String(value || '').toLowerCase().includes(keyword),
    ),
  )
})
function optionLabel(model) {
  return model.alias || model.label || model.name
}
function applySettings(settings) {
  const saved = (settings.services || []).find(
    (s) => s.enabled && s.id === settings.active,
  )
  const names = new Set(models.value.map((m) => m.name))
  const stored = Array.isArray(saved?.models)
    ? saved.models
    : saved?.model
      ? [saved.model]
      : []
  const removed = stored.filter((id) => !names.has(id))
  chosen.value = stored.filter((id) => names.has(id))
  defaultModel.value =
    saved?.model && chosen.value.includes(saved.model)
      ? saved.model
      : chosen.value[0] || ''
  pruneNotice.value = removed.length
    ? `平台已停用模型 ${removed.join('、')}，已从个人选择中移除。`
    : ''
  data.value = { ...settings, theme: settings.theme || 'system' }
}
async function load() {
  failed.value = false
  try {
    const [settings, catalog] = await Promise.all([
      fetchSettings(),
      listModelCatalog(),
    ])
    models.value = (Array.isArray(catalog?.models) ? catalog.models : []).filter(
      (m) => m && typeof m.name === 'string' && m.name.trim(),
    )
    applySettings(settings)
  } catch {
    failed.value = true
  }
}
onMounted(load)
function toggleChoice() {
  if (!chosen.value.includes(defaultModel.value)) {
    defaultModel.value = chosen.value[0] || ''
  }
}
function chooseDefault(model) {
  defaultModel.value = model || ''
}
async function changeTheme(theme) {
  if (saving.value) return
  saving.value = true
  try {
    const result = await saveTheme(theme)
    data.value = { ...data.value, theme: result.theme }
    ElMessage.success('已保存')
  } catch {
    // 请求层已统一提示错误
  } finally {
    saving.value = false
  }
}
async function save() {
  if (saving.value) return
  if (chosen.value.length && !chosen.value.includes(defaultModel.value)) {
    ElMessage.warning('默认模型必须是已勾选的模型')
    return
  }
  const services = chosen.value.length
    ? [
        {
          id: 'default',
          name: '我的模型选择',
          enabled: true,
          model: defaultModel.value,
          models: [...chosen.value],
        },
      ]
    : []
  const next = {
    theme: data.value.theme,
    active: services.length ? 'default' : '',
    services,
  }
  saving.value = true
  try {
    const result = await saveSettings(next)
    applySettings(result)
    ElMessage.success('已保存')
  } catch {
    // 请求层已统一提示错误
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section
    class="module model-settings"
    v-loading="saving || (!data && !failed)"
  >
    <header>
      <div>
        <h2>偏好设置</h2>
        <p class="page-description">
          个人偏好：主题与可用模型选择；模型目录、接入地址、密钥与参数由管理员在「平台配置」统一维护。
        </p>
      </div>
    </header>
    <el-button v-if="failed" @click="load">重新加载</el-button>
    <template v-if="data">
      <el-alert
        v-if="pruneNotice"
        :title="pruneNotice"
        type="warning"
        :closable="false"
        show-icon
      />
      <el-card shadow="never">
        <header>
          <strong>主题偏好</strong>
          <el-radio-group :model-value="data.theme" @change="changeTheme">
            <el-radio-button
              v-for="(label, k) in {
                system: '跟随系统',
                light: '浅色',
                dark: '深色',
              }"
              :key="k"
              :value="k"
              >{{ label }}</el-radio-button
            >
          </el-radio-group>
        </header>
      </el-card>
      <section class="panel">
        <h2>
          <el-icon><Setting /></el-icon>模型选择
        </h2>
        <p class="field-note">
          勾选你希望使用的平台已启用模型，AI 对话只显示你勾选的模型。未勾选任何模型并保存时，将使用平台已启用的全部模型。模型接入信息与参数由平台统一维护。
        </p>
        <div v-if="models.length" class="defaults">
          <label>
            默认模型
            <ModelSelector
              :model-value="defaultModel"
              :models="selectedChoices"
              @update:model-value="chooseDefault"
            />
          </label>
          <span class="field-note">默认模型只能从已勾选的模型中选择。</span>
        </div>
        <template v-if="models.length">
          <header class="model-pick-header">
            <strong
              >平台已启用模型
              <span class="service-count">{{ models.length }}</span></strong
            >
            <el-input
              v-model="search"
              class="search"
              clearable
              :prefix-icon="Search"
              placeholder="搜索模型名称、显示名或别名"
            />
          </header>
          <el-checkbox-group
            v-model="chosen"
            class="model-pick-list"
            @change="toggleChoice"
          >
            <el-checkbox
              v-for="model in visibleModels"
              :key="model.name"
              :value="model.name"
              border
              class="model-pick"
            >
              <span class="model-pick-name">{{ optionLabel(model) }}</span>
              <span class="model-pick-id">{{ model.name }}</span>
              <span class="model-pick-tags">
                <el-tag v-if="model.vision" size="small" type="success"
                  >视觉</el-tag
                >
                <el-tag v-if="model.tools" size="small" type="info"
                  >工具</el-tag
                >
              </span>
            </el-checkbox>
          </el-checkbox-group>
          <el-empty
            v-if="!visibleModels.length"
            :image-size="80"
            description="没有匹配的模型"
          />
        </template>
        <el-empty
          v-else
          :image-size="80"
          description="平台尚未启用模型，请联系管理员在「平台配置」中添加并启用"
        />
        <div class="form-actions">
          <el-button type="primary" :loading="saving" @click="save"
            >保存选择</el-button
          >
        </div>
      </section>
    </template>
  </section>
</template>
