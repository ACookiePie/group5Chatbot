<template>
  <div class="page">
    <div class="page-header">
      <h2>预约管理</h2>
      <el-button type="primary" @click="openCreate">新增预约</el-button>
    </div>

    <el-form :inline="true" class="filter-bar" @submit.prevent>
      <el-form-item label="预约日期">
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
        <el-select v-model="filters.status" clearable placeholder="全部状态" style="width: 140px">
          <el-option v-for="(label, value) in STATUS_LABELS" :key="value" :label="label" :value="value" />
        </el-select>
      </el-form-item>
      <el-form-item label="会员">
        <el-input v-model="filters.memberName" placeholder="会员姓名" clearable @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </el-form-item>
    </el-form>

    <div v-if="error" class="state-box">
      <ErrorState text="预约列表加载失败" @retry="fetchList" />
    </div>
    <template v-else>
      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column prop="memberName" label="会员" min-width="100" />
        <el-table-column prop="project" label="预约项目" min-width="140" show-overflow-tooltip />
        <el-table-column prop="appointTime" label="预约时间" min-width="170" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="plain">
              {{ STATUS_LABELS[row.status] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING'"
              link
              type="success"
              size="small"
              @click="changeStatus(row, 'CONFIRMED', '确认预约')"
            >确认</el-button>
            <el-button
              v-if="row.status === 'CONFIRMED'"
              link
              type="success"
              size="small"
              @click="changeStatus(row, 'DONE', '完成预约')"
            >完成</el-button>
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'CONFIRMED'"
              link
              type="warning"
              size="small"
              @click="changeStatus(row, 'CANCELLED', '取消预约')"
            >取消</el-button>
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'CONFIRMED'"
              link
              type="primary"
              size="small"
              @click="openEdit(row)"
            >编辑</el-button>
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'CANCELLED'"
              link
              type="danger"
              size="small"
              @click="onDelete(row)"
            >删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState text="暂无预约记录" />
        </template>
      </el-table>
      <AppPagination :page="page" :size="size" :total="total" @change="onPageChange" />
    </template>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑预约' : '新增预约'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="会员ID" prop="memberId">
          <el-input-number
            v-model="form.memberId"
            :min="1"
            :step="1"
            :precision="0"
            placeholder="已存在的会员 ID"
          />
        </el-form-item>
        <el-form-item label="预约项目" prop="project">
          <el-input v-model="form.project" maxlength="100" show-word-limit placeholder="例如 艾灸调理" />
        </el-form-item>
        <el-form-item label="预约时间" prop="appointTime">
          <el-date-picker
            v-model="form.appointTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选择预约时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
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
import AppPagination from '@/components/AppPagination.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import {
  createAppointment,
  deleteAppointment,
  listAppointments,
  updateAppointment,
  updateAppointmentStatus,
} from '@/api/appointment'

const STATUS_LABELS = { PENDING: '待确认', CONFIRMED: '已确认', DONE: '已完成', CANCELLED: '已取消' }
const TAG_TYPES = { PENDING: 'warning', CONFIRMED: 'primary', DONE: 'success', CANCELLED: 'info' }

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
const form = reactive({ memberId: undefined, project: '', appointTime: '', remark: '' })

const rules = {
  memberId: [{ required: true, message: '请填写会员 ID', trigger: 'change' }],
  project: [{ required: true, message: '请填写预约项目', trigger: 'blur' }],
  appointTime: [{ required: true, message: '请选择预约时间', trigger: 'change' }],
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
    const data = await listAppointments(buildParams())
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
  form.project = ''
  form.appointTime = ''
  form.remark = ''
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  form.memberId = row.memberId
  form.project = row.project
  form.appointTime = row.appointTime
  form.remark = row.remark || ''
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
      appointTime: form.appointTime,
      remark: form.remark.trim(),
    }
    if (editingId.value) {
      await updateAppointment(editingId.value, payload)
      ElMessage.success('预约已更新')
    } else {
      await createAppointment(payload)
      ElMessage.success('预约已创建')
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
    await ElMessageBox.confirm(`确定对「${row.memberName} - ${row.project}」执行${actionLabel}吗？`, actionLabel, {
      type: 'warning',
      confirmButtonText: '确定',
      cancelButtonText: '取消',
    })
    await updateAppointmentStatus(row.id, status)
    ElMessage.success(`${actionLabel}成功`)
    await fetchList()
  } catch (e) {
    // 取消或请求失败
  }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.memberName} - ${row.project}」的预约吗？`, '删除预约', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await deleteAppointment(row.id)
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

<style scoped>
.page {
  padding: 16px;
}
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.page-header h2 {
  margin: 0;
  font-size: 20px;
}
.filter-bar {
  margin-bottom: 4px;
}
.state-box {
  padding: 24px 0;
}
</style>
