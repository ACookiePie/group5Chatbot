<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { listRateLimits, updateRateLimit } from '@/api/admin/rateLimit'

const DIMENSION_LABELS = {
  'chat:perMinute': '每分钟请求上限',
  'chat:perDay': '每用户每日调用上限',
}

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const savingDimension = ref('')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    rows.value = await listRateLimits()
  } catch (error) {
    loadError.value = error.message || '限流规则加载失败'
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function saveRow(row) {
  savingDimension.value = row.dimension
  try {
    const updated = await updateRateLimit(row.dimension, {
      limitCount: row.limitCount,
      windowSeconds: row.windowSeconds,
      enabled: row.enabled,
      description: row.description || '',
    })
    const index = rows.value.findIndex((item) => item.dimension === row.dimension)
    if (index >= 0) rows.value[index] = updated
    ElMessage.success('限流规则已保存，立即生效')
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    savingDimension.value = ''
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">管理后台</div>
        <h1 class="page-title">限流配置</h1>
        <p class="page-description">配置每分钟与每日调用上限；保存后清空规则缓存立即生效，超限请求返回 429 / 42900。</p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <section class="panel">
      <div class="panel-header">
        <span class="panel-title">限流规则</span>
        <span class="field-note">共 {{ rows.length }} 条</span>
      </div>
      <div class="panel-body">
        <ErrorState v-if="loadError" :text="loadError" @retry="load" />
        <template v-else>
          <el-table v-loading="loading" :data="rows" row-key="dimension" stripe>
            <el-table-column label="维度" min-width="190">
              <template #default="{ row }">
                <strong>{{ DIMENSION_LABELS[row.dimension] || row.dimension }}</strong>
                <div class="field-note">{{ row.dimension }}</div>
              </template>
            </el-table-column>
            <el-table-column label="限制次数" min-width="140">
              <template #default="{ row }">
                <el-input-number v-model="row.limitCount" :min="0" :step="1" :precision="0" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="窗口（秒）" min-width="140">
              <template #default="{ row }">
                <el-input-number v-model="row.windowSeconds" :min="1" :max="86400" :step="1" :precision="0" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="启用" width="90">
              <template #default="{ row }">
                <el-switch v-model="row.enabled" :active-value="1" :inactive-value="0" />
              </template>
            </el-table-column>
            <el-table-column label="说明" min-width="180">
              <template #default="{ row }">
                <el-input v-model="row.description" maxlength="255" placeholder="说明" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button
                  type="primary"
                  link
                  :loading="savingDimension === row.dimension"
                  @click="saveRow(row)"
                >
                  保存
                </el-button>
              </template>
            </el-table-column>
            <template #empty><EmptyState text="暂无限流规则" /></template>
          </el-table>
        </template>
      </div>
    </section>
  </div>
</template>
