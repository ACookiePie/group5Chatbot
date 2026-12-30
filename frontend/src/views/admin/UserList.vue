<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Lock, Refresh, Search } from '@element-plus/icons-vue'
import { listUsers, resetUserPassword, updateUserRole, updateUserStatus } from '@/api/admin/user'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/format'
import { roleLabel } from '@/utils/labels'

const auth = useAuthStore()
const currentUserId = computed(() => auth.user?.id)

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const query = reactive({ keyword: '', status: '', role: '', page: 1, size: 20 })

async function fetchUsers() {
  loading.value = true
  loadError.value = ''
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    if (query.status !== '' && query.status !== null && query.status !== undefined) params.status = query.status
    if (query.role) params.role = query.role
    const page = await listUsers(params)
    rows.value = page.list || []
    total.value = page.total || 0
    query.page = page.page || query.page
    query.size = page.size || query.size
  } catch (error) {
    loadError.value = error.message || '用户列表加载失败'
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  fetchUsers()
}

function resetQuery() {
  query.keyword = ''
  query.status = ''
  query.role = ''
  query.page = 1
  query.size = 20
  fetchUsers()
}

function handlePageChange(page) {
  query.page = page
  fetchUsers()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  fetchUsers()
}

async function toggleStatus(row) {
  const disabling = row.status === 1
  const action = disabling ? '禁用' : '启用'
  try {
    await ElMessageBox.confirm(
      disabling
        ? `确定禁用用户「${row.username}」吗？禁用后该用户已签发的 token 立即失效。`
        : `确定启用用户「${row.username}」吗？`,
      `${action}用户`,
      { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' },
    )
    await updateUserStatus(row.id, disabling ? 0 : 1)
    ElMessage.success(`已${action}用户`)
    await fetchUsers()
  } catch {
    // 取消或请求失败
  }
}

async function toggleRole(row) {
  const nextRole = row.role === 'admin' ? 'user' : 'admin'
  const action = nextRole === 'admin' ? '设为管理员' : '设为普通用户'
  try {
    await ElMessageBox.confirm(
      `确定将「${row.username}」${action}吗？`,
      '调整角色',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    )
    await updateUserRole(row.id, nextRole)
    ElMessage.success('角色已更新')
    await fetchUsers()
  } catch {
    // 取消或请求失败
  }
}

const resetDialogVisible = ref(false)
const resetTarget = ref(null)
const resetPasswordInput = ref('')
const resetting = ref(false)
const resultDialogVisible = ref(false)
const passwordResult = ref(null)

function openReset(row) {
  if (row.id === currentUserId.value) {
    ElMessage.warning('当前账号请在账户设置中修改密码')
    return
  }
  resetTarget.value = row
  resetPasswordInput.value = ''
  resetDialogVisible.value = true
}

async function submitReset() {
  if (!resetTarget.value) return
  resetting.value = true
  try {
    const result = await resetUserPassword(resetTarget.value.id, resetPasswordInput.value.trim())
    resetDialogVisible.value = false
    passwordResult.value = result
    resultDialogVisible.value = true
    await fetchUsers()
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    resetting.value = false
  }
}

function closeResult() {
  resultDialogVisible.value = false
  passwordResult.value = null
}

async function copyPassword() {
  if (!passwordResult.value?.password) return
  try {
    await navigator.clipboard.writeText(passwordResult.value.password)
    ElMessage.success('密码已复制')
  } catch {
    ElMessage.warning('复制失败，请手动记录密码')
  }
}

onMounted(fetchUsers)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">管理后台</div>
        <h1 class="page-title">用户管理</h1>
        <p class="page-description">搜索用户、启用或禁用账号、调整角色与重置密码；禁用、改密会使该用户已签发 token 立即失效。</p>
      </div>
      <div class="inline-actions">
        <el-button :icon="Refresh" @click="fetchUsers">刷新</el-button>
      </div>
    </div>

    <section class="panel">
      <div class="panel-header">
        <span class="panel-title">用户列表</span>
        <span class="field-note">共 {{ total }} 位用户</span>
      </div>
      <div class="panel-body">
        <el-form :inline="true" class="filter-bar" @submit.prevent>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" class="filter-input" placeholder="用户名或昵称" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" class="filter-select-sm" clearable placeholder="全部">
              <el-option label="正常" :value="1" />
              <el-option label="禁用" :value="0" />
            </el-select>
          </el-form-item>
          <el-form-item label="角色">
            <el-select v-model="query.role" class="filter-select-sm" clearable placeholder="全部">
              <el-option label="普通用户" value="user" />
              <el-option label="管理员" value="admin" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <ErrorState v-if="loadError" :text="loadError" @retry="fetchUsers" />
        <template v-else>
          <el-table v-loading="loading" :data="rows" row-key="id" stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="用户名" min-width="150">
              <template #default="{ row }">
                <strong>{{ row.username }}</strong>
                <el-tag v-if="row.id === currentUserId" size="small" type="info" class="tag-gap">当前账号</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="nickname" label="昵称" min-width="120">
              <template #default="{ row }">{{ row.nickname || '—' }}</template>
            </el-table-column>
            <el-table-column prop="phone" label="联系电话" min-width="130">
              <template #default="{ row }">{{ row.phone || '—' }}</template>
            </el-table-column>
            <el-table-column label="角色" width="110">
              <template #default="{ row }">
                <el-tag :type="row.role === 'admin' ? 'danger' : 'info'" size="small" effect="plain">
                  {{ roleLabel(row.role) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">
                  {{ row.status === 1 ? '正常' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="最近登录" min-width="160">
              <template #default="{ row }">{{ formatDateTime(row.lastLoginTime) }}</template>
            </el-table-column>
            <el-table-column label="创建时间" min-width="160">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="280" fixed="right">
              <template #default="{ row }">
                <el-button
                  link
                  :type="row.status === 1 ? 'warning' : 'success'"
                  :disabled="row.id === currentUserId"
                  @click="toggleStatus(row)"
                >
                  {{ row.status === 1 ? '禁用' : '启用' }}
                </el-button>
                <el-button link type="primary" :disabled="row.id === currentUserId" @click="toggleRole(row)">
                  {{ row.role === 'admin' ? '设为普通用户' : '设为管理员' }}
                </el-button>
                <el-tooltip :disabled="row.id !== currentUserId" content="当前账号请在账户设置中修改密码" placement="top">
                  <span>
                    <el-button link type="primary" :icon="Lock" :disabled="row.id === currentUserId" @click="openReset(row)">重置密码</el-button>
                  </span>
                </el-tooltip>
              </template>
            </el-table-column>
            <template #empty><EmptyState text="暂无用户" /></template>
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

    <el-dialog v-model="resetDialogVisible" title="重置密码" width="min(480px, calc(100vw - 24px))" :close-on-click-modal="false">
      <p>将为用户 <strong>{{ resetTarget?.username }}</strong> 重置密码；重置后该用户旧密码与已登录 token 立即失效。</p>
      <el-form label-position="top" class="section-gap" @submit.prevent="submitReset">
        <el-form-item label="新密码（留空自动生成 12 位临时密码）">
          <el-input v-model="resetPasswordInput" type="password" show-password maxlength="64" placeholder="8-64 位，含字母和数字" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resultDialogVisible" title="新密码（仅显示一次）" width="min(480px, calc(100vw - 24px))" :close-on-click-modal="false" @closed="closeResult">
      <template v-if="passwordResult">
        <p>已为用户 <strong>{{ passwordResult.username }}</strong> 重置密码，请立即记录，关闭后不再显示：</p>
        <div class="panel stat-card section-gap">
          <div class="inline-actions">
            <code>{{ passwordResult.password }}</code>
            <el-button link type="primary" @click="copyPassword">复制</el-button>
          </div>
          <p class="field-note">{{ passwordResult.generated ? '系统生成的临时密码，建议提醒用户登录后修改。' : '管理员设置的新密码。' }}</p>
        </div>
      </template>
      <template #footer>
        <el-button type="primary" @click="closeResult">我已记录</el-button>
      </template>
    </el-dialog>
  </div>
</template>
