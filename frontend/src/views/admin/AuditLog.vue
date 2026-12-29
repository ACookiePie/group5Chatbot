<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { listAuditLogs } from '@/api/admin/audit'
import { formatDateTime } from '@/utils/format'

const MODULE_OPTIONS = [
  'ADMIN_USER',
  'PLATFORM_CONFIG',
  'RATE_LIMIT',
  'INVENTORY',
  'MEMBER',
  'SESSION',
  'APPOINTMENT',
  'SERVICE_ORDER',
  'ASSISTANT',
  'ANNOUNCEMENT',
  'KNOWLEDGE',
]

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const query = reactive({
  module: '',
  username: '',
  success: '',
  dateRange: [],
  page: 1,
  size: 20,
})

async function fetchAudits() {
  loading.value = true
  loadError.value = ''
  try {
    const params = { page: query.page, size: query.size }
    if (query.module) params.module = query.module
    if (query.username.trim()) params.username = query.username.trim()
    if (query.success !== '' && query.success !== null && query.success !== undefined) params.success = query.success
    if (Array.isArray(query.dateRange) && query.dateRange.length === 2) {
      params.dateStart = query.dateRange[0]
      params.dateEnd = query.dateRange[1]
    }
    const page = await listAuditLogs(params)
    rows.value = page.list || []
    total.value = page.total || 0
    query.page = page.page || query.page
    query.size = page.size || query.size
  } catch (error) {
    loadError.value = error.message || '审计日志加载失败'
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  fetchAudits()
}

function resetQuery() {
  query.module = ''
  query.username = ''
  query.success = ''
  query.dateRange = []
  query.page = 1
  query.size = 20
  fetchAudits()
}

function handlePageChange(page) {
  query.page = page
  fetchAudits()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  fetchAudits()
}

onMounted(fetchAudits)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">管理后台</div>
        <h1 class="page-title">审计日志</h1>
        <p class="page-description">按模块、操作人、时间与结果查询系统写操作记录；参数已脱敏保存。</p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="fetchAudits">刷新</el-button>
      </div>
    </div>

    <section class="panel">
      <div class="panel-header">
        <span class="panel-title">日志列表</span>
        <span class="field-note">共 {{ total }} 条</span>
      </div>
      <div class="panel-body">
        <el-form :inline="true" class="filter-bar" @submit.prevent>
          <el-form-item label="模块">
            <el-select v-model="query.module" class="filter-select-sm" clearable filterable placeholder="全部模块">
              <el-option v-for="item in MODULE_OPTIONS" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
          <el-form-item label="操作人">
            <el-input v-model="query.username" class="filter-input" placeholder="用户名" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="结果">
            <el-select v-model="query.success" class="filter-select-sm" clearable placeholder="全部">
              <el-option label="成功" :value="1" />
              <el-option label="失败" :value="0" />
            </el-select>
          </el-form-item>
          <el-form-item label="时间">
            <el-date-picker v-model="query.dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" clearable />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <ErrorState v-if="loadError" :text="loadError" @retry="fetchAudits" />
        <template v-else>
          <el-table v-loading="loading" :data="rows" row-key="id" stripe>
            <el-table-column label="时间" min-width="160">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作人" min-width="110">
              <template #default="{ row }">{{ row.username || '匿名' }}</template>
            </el-table-column>
            <el-table-column prop="module" label="模块" width="140" />
            <el-table-column prop="action" label="动作" min-width="130" />
            <el-table-column prop="method" label="方法" min-width="130" />
            <el-table-column prop="path" label="路径" min-width="180" show-overflow-tooltip />
            <el-table-column prop="paramsMasked" label="参数（脱敏）" min-width="200" show-overflow-tooltip />
            <el-table-column prop="ip" label="IP" min-width="120" />
            <el-table-column label="结果" width="90">
              <template #default="{ row }">
                <el-tag :type="row.success === 1 ? 'success' : 'danger'" size="small" effect="plain">
                  {{ row.success === 1 ? '成功' : '失败' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="耗时" width="90">
              <template #default="{ row }">{{ row.durationMs ?? '—' }} ms</template>
            </el-table-column>
            <el-table-column prop="errorMsg" label="错误" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.errorMsg || '—' }}</template>
            </el-table-column>
            <template #empty><EmptyState text="暂无审计日志" /></template>
          </el-table>
          <div v-if="total > 0" class="pagination-wrap">
            <el-pagination
              v-model:current-page="query.page"
              v-model:page-size="query.size"
              :page-sizes="[10, 20, 50]"
              :total="total"
              layout="total, sizes, prev, pager, next"
              background
              @current-change="handlePageChange"
              @size-change="handleSizeChange"
            />
          </div>
        </template>
      </div>
    </section>
  </div>
</template>
