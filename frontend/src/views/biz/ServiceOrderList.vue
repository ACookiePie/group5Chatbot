<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">门店业务</div>
        <h1 class="page-title">服务单管理</h1>
        <p class="page-description">服务单进行中可修改、完成或取消；完成后仅可删除，终态不可再流转。</p>
      </div>
      <div class="inline-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">新增服务单</el-button>
      </div>
    </div>

    <section class="panel">
      <div class="panel-header">
        <span class="panel-title">服务单列表</span>
        <span class="field-note">共 {{ total }} 条</span>
      </div>
      <div class="panel-body">
        <el-form :inline="true" class="filter-bar" @submit.prevent>
          <el-form-item label="开始日期">
            <el-date-picker
              v-model="dateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              clearable
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.status" class="filter-select-sm" clearable placeholder="全部状态">
              <el-option v-for="(label, value) in STATUS_LABELS" :key="value" :label="label" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="会员">
            <el-input
              v-model="filters.memberName"
              class="filter-input"
              placeholder="会员姓名"
              clearable
              @keyup.enter="search"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="search">查询</el-button>
            <el-button :icon="Refresh" @click="reset">重置</el-button>
          </el-form-item>
        </el-form>

        <ErrorState v-if="error" text="服务单列表加载失败" @retry="fetchList" />
        <template v-else>
          <el-table v-loading="loading" :data="list" row-key="id" stripe>
            <el-table-column prop="memberName" label="会员" min-width="100" />
            <el-table-column prop="project" label="服务项目" min-width="140" show-overflow-tooltip />
            <el-table-column prop="serverName" label="服务人" min-width="100" />
            <el-table-column prop="startTime" label="开始时间" min-width="170" />
            <el-table-column label="状态" width="110">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)" effect="plain">
                  {{ STATUS_LABELS[row.status] || row.status }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="materialNote" label="耗材备注" min-width="150" show-overflow-tooltip />
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="row.status === 'IN_PROGRESS'"
                  link
                  type="success"
                  size="small"
                  @click="changeStatus(row, 'DONE', '完成服务单')"
                >完成</el-button>
                <el-button
                  v-if="row.status === 'IN_PROGRESS'"
                  link
                  type="warning"
                  size="small"
                  @click="changeStatus(row, 'CANCELLED', '取消服务单')"
                >取消</el-button>
                <el-button
                  v-if="row.status === 'IN_PROGRESS'"
                  link
                  type="primary"
                  size="small"
                  @click="openEdit(row)"
                >编辑</el-button>
                <el-button
                  v-if="row.status !== 'IN_PROGRESS'"
                  link
                  type="danger"
                  size="small"
                  @click="onDelete(row)"
                >删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <EmptyState text="暂无服务单" />
            </template>
          </el-table>
          <AppPagination
            v-if="total > 0"
            :page="page"
            :size="size"
            :total="total"
            @change="onPageChange"
          />
        </template>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑服务单' : '新增服务单'"
      width="min(520px, calc(100vw - 24px))"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="会员" prop="memberId">
          <MemberSelect
            v-model="form.memberId"
            :initial-name="form.memberName"
            :initial-phone-masked="form.memberPhoneMasked"
            :initial-level="form.memberLevel"
          />
        </el-form-item>
        <el-form-item label="服务项目" prop="project">
          <el-input v-model="form.project" maxlength="100" show-word-limit placeholder="例如 推拿理疗" />
        </el-form-item>
        <el-form-item label="服务人" prop="serverName">
          <el-input v-model="form.serverName" maxlength="50" show-word-limit placeholder="例如 王药师" />
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-date-picker
            v-model="form.startTime"
            class="full-width"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择开始时间"
          />
        </el-form-item>
        <el-form-item label="耗材备注" prop="materialNote">
          <el-input
            v-model="form.materialNote"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import AppPagination from '@/components/AppPagination.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import MemberSelect from '@/components/MemberSelect.vue'
import {
  createServiceOrder,
  deleteServiceOrder,
  listServiceOrders,
  updateServiceOrder,
  updateServiceOrderStatus,
} from '@/api/serviceOrder'

const STATUS_LABELS = { IN_PROGRESS: '进行中', DONE: '已完成', CANCELLED: '已取消' }
const TAG_TYPES = { IN_PROGRESS: 'primary', DONE: 'success', CANCELLED: 'info' }

const dateRange = ref([])
const filters = reactive({ status: '', memberName: '' })
const page = ref(1)
const size = ref(20)
const total = ref(0)
const list = ref([])
const loading = ref(false)
const error = ref(false)

const dialogVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref(null)
const form = reactive({
  memberId: undefined,
  memberName: '',
  memberPhoneMasked: '',
  memberLevel: '',
  project: '',
  serverName: '',
  startTime: '',
  materialNote: '',
})

const rules = {
  memberId: [{ required: true, message: '请选择会员', trigger: 'change' }],
  project: [{ required: true, message: '请填写服务项目', trigger: 'blur' }],
  serverName: [{ required: true, message: '请填写服务人', trigger: 'blur' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
}

function statusTagType(status) {
  return TAG_TYPES[status] || 'info'
}

function buildParams() {
  const params = { page: page.value, size: size.value }
  if (Array.isArray(dateRange.value) && dateRange.value.length === 2) {
    params.dateStart = dateRange.value[0]
    params.dateEnd = dateRange.value[1]
  }
  if (filters.status) params.status = filters.status
  if (filters.memberName.trim()) params.memberName = filters.memberName.trim()
  return params
}

async function fetchList() {
  loading.value = true
  error.value = false
  try {
    const data = await listServiceOrders(buildParams())
    list.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    error.value = true
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  fetchList()
}

function reset() {
  dateRange.value = []
  filters.status = ''
  filters.memberName = ''
  search()
}

function onPageChange({ page: p, size: s }) {
  page.value = p
  size.value = s
  fetchList()
}

function resetForm() {
  form.memberId = undefined
  form.memberName = ''
  form.memberPhoneMasked = ''
  form.memberLevel = ''
  form.project = ''
  form.serverName = ''
  form.startTime = ''
  form.materialNote = ''
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  resetForm()
  form.memberId = row.memberId
  form.memberName = row.memberName || ''
  form.project = row.project
  form.serverName = row.serverName
  form.startTime = row.startTime
  form.materialNote = row.materialNote || ''
  dialogVisible.value = true
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    const payload = {
      memberId: form.memberId,
      project: form.project.trim(),
      serverName: form.serverName.trim(),
      startTime: form.startTime,
      materialNote: form.materialNote.trim(),
    }
    if (editingId.value) {
      await updateServiceOrder(editingId.value, payload)
      ElMessage.success('服务单已更新')
    } else {
      await createServiceOrder(payload)
      ElMessage.success('服务单已创建')
    }
    dialogVisible.value = false
    await fetchList()
  } catch (e) {
    // request.js 已统一提示
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, status, actionLabel) {
  try {
    await ElMessageBox.confirm(
      `确定对「${row.memberName} - ${row.project}」执行${actionLabel}吗？`,
      actionLabel,
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    )
    await updateServiceOrderStatus(row.id, status)
    ElMessage.success(`${actionLabel}成功`)
    await fetchList()
  } catch (e) {
    // 取消或请求失败
  }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.memberName} - ${row.project}」的服务单吗？`, '删除服务单', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await deleteServiceOrder(row.id)
    ElMessage.success('已删除')
    if (list.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await fetchList()
  } catch (e) {
    // 取消或请求失败
  }
}

onMounted(fetchList)
</script>
