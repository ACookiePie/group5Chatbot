<script setup>
import { onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { getStatsOverview, getStatsTrend } from '@/api/admin/stats'

const loading = ref(false)
const loadError = ref('')
const overview = ref(null)
const trend = ref([])
const days = ref(7)

function formatNumber(value) {
  return Number(value || 0).toLocaleString('zh-CN')
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const [overviewData, trendData] = await Promise.all([
      getStatsOverview(),
      getStatsTrend(days.value),
    ])
    overview.value = overviewData
    trend.value = trendData || []
  } catch (error) {
    loadError.value = error.message || '统计数据加载失败'
  } finally {
    loading.value = false
  }
}

function onDaysChange() {
  load()
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">管理后台</div>
        <h1 class="page-title">统计概览</h1>
        <p class="page-description">用户、会话、消息、Token、会员与低库存汇总，以及近 N 天调用次数与 Token 用量趋势。</p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <ErrorState v-if="loadError" :text="loadError" @retry="load" />
    <template v-else>
      <div class="stat-grid">
        <div class="stat-card">
          <div class="stat-label">用户数</div>
          <div class="stat-value">{{ formatNumber(overview?.userCount) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">会话数</div>
          <div class="stat-value">{{ formatNumber(overview?.sessionCount) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">消息数</div>
          <div class="stat-value">{{ formatNumber(overview?.messageCount) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">Token 合计</div>
          <div class="stat-value">{{ formatNumber(overview?.totalTokens) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">会员数</div>
          <div class="stat-value">{{ formatNumber(overview?.memberCount) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">低库存条目</div>
          <div class="stat-value" :class="{ 'low-stock-text': Number(overview?.lowInventoryCount) > 0 }">
            {{ formatNumber(overview?.lowInventoryCount) }}
          </div>
        </div>
      </div>

      <section class="panel">
        <div class="panel-header">
          <span class="panel-title">每日趋势</span>
          <el-select v-model="days" class="filter-select-sm" @change="onDaysChange">
            <el-option label="近 7 天" :value="7" />
            <el-option label="近 14 天" :value="14" />
            <el-option label="近 30 天" :value="30" />
          </el-select>
        </div>
        <div class="panel-body">
          <el-table v-loading="loading" :data="trend" row-key="date" stripe>
            <el-table-column prop="date" label="日期" min-width="120" />
            <el-table-column label="调用次数" min-width="110">
              <template #default="{ row }">{{ formatNumber(row.requestCount) }}</template>
            </el-table-column>
            <el-table-column label="输入 Token" min-width="120">
              <template #default="{ row }">{{ formatNumber(row.promptTokens) }}</template>
            </el-table-column>
            <el-table-column label="输出 Token" min-width="120">
              <template #default="{ row }">{{ formatNumber(row.completionTokens) }}</template>
            </el-table-column>
            <el-table-column label="总 Token" min-width="120">
              <template #default="{ row }">{{ formatNumber(row.totalTokens) }}</template>
            </el-table-column>
            <template #empty><EmptyState text="暂无用量数据" /></template>
          </el-table>
        </div>
      </section>
    </template>
  </div>
</template>
