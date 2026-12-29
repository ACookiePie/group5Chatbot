<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Delete,
  EditPen,
  Plus,
  Refresh,
  Search,
} from '@element-plus/icons-vue'
import { createMember, deleteMember, searchMembers, updateMember } from '@/api/member'
import { avatarInitial, formatDate, formatDateTime } from '@/utils/format'
import {
  CONSTITUTION_LABELS,
  CONSTITUTION_OPTIONS,
  FOCUS_AREA_SUGGESTIONS,
  GENDER_LABELS,
  GENDER_OPTIONS,
  MEMBER_STATUS_LABELS,
  MEMBER_STATUS_OPTIONS,
} from '@/utils/labels'

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)

const query = reactive({
  keyword: '',
  status: '',
  constitutionType: '',
  page: 1,
  size: 10,
})

const dialogVisible = ref(false)
const dialogMode = ref('create')
const editingId = ref(null)
const saving = ref(false)
const formRef = ref()

const emptyForm = () => ({
  displayName: '',
  gender: 'UNSPECIFIED',
  phone: '',
  birthDate: '',
  constitutionType: 'UNKNOWN',
  focusAreas: [],
  remark: '',
  status: 'ACTIVE',
})

const memberForm = reactive(emptyForm())

const rules = {
  displayName: [
    { required: true, message: '请输入会员姓名或显示名称', trigger: 'blur' },
    { min: 2, max: 30, message: '显示名称长度为 2-30 个字符', trigger: 'blur' },
  ],
  phone: [
    {
      pattern: /^[0-9+\-\s]{6,20}$/,
      message: '联系电话格式不正确',
      trigger: 'blur',
    },
  ],
}

function assignForm(source) {
  Object.assign(memberForm, emptyForm(), {
    displayName: source.displayName || '',
    gender: source.gender || 'UNSPECIFIED',
    phone: source.phone || '',
    birthDate: source.birthDate || '',
    constitutionType: source.constitutionType || 'UNKNOWN',
    focusAreas: [...(source.focusAreas || [])],
    remark: source.remark || '',
    status: source.status || 'ACTIVE',
  })
}

async function fetchMembers() {
  loading.value = true
  loadError.value = ''
  try {
    const params = {
      page: query.page,
      size: query.size,
    }
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    if (query.status) params.status = query.status
    if (query.constitutionType) params.constitutionType = query.constitutionType
    const page = await searchMembers(params)
    rows.value = page.items || []
    total.value = page.total || 0
  } catch (error) {
    loadError.value = error.message || '会员列表加载失败'
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  fetchMembers()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  query.constitutionType = ''
  query.page = 1
  query.size = 10
  fetchMembers()
}

function handlePageChange(page) {
  query.page = page
  fetchMembers()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  fetchMembers()
}

function openCreate() {
  dialogMode.value = 'create'
  editingId.value = null
  assignForm(emptyForm())
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row) {
  dialogMode.value = 'edit'
  editingId.value = row.id
  assignForm(row)
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

function buildPayload() {
  return {
    displayName: memberForm.displayName.trim(),
    gender: memberForm.gender,
    phone: memberForm.phone.trim(),
    birthDate: memberForm.birthDate || null,
    constitutionType: memberForm.constitutionType,
    focusAreas: memberForm.focusAreas.map((item) => item.trim()).filter(Boolean),
    remark: memberForm.remark.trim(),
    status: memberForm.status,
  }
}

async function saveMember() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const payload = buildPayload()
  if (payload.focusAreas.length > 8) {
    ElMessage.warning('调养关注最多选择 8 项')
    return
  }
  if (payload.focusAreas.some((item) => item.includes(',') || item.length > 20)) {
    ElMessage.warning('单个关注项不能包含逗号，且不超过 20 个字符')
    return
  }

  saving.value = true
  try {
    if (dialogMode.value === 'create') {
      await createMember(payload)
      ElMessage.success('会员档案已创建')
      query.page = 1
    } else {
      await updateMember(editingId.value, payload)
      ElMessage.success('会员档案已更新')
    }
    dialogVisible.value = false
    await fetchMembers()
  } catch (error) {
    ElMessage.error(error.message || '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function removeMember(row) {
  try {
    await ElMessageBox.confirm(
      `删除后将不再显示会员“${row.displayName}”的档案，绑定的登录账户不受影响。`,
      '删除会员档案',
      {
        confirmButtonText: '删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger',
      },
    )
  } catch {
    return
  }
  try {
    await deleteMember(row.id)
    ElMessage.success('会员档案已删除')
    if (rows.value.length === 1 && query.page > 1) {
      query.page -= 1
    }
    await fetchMembers()
  } catch (error) {
    ElMessage.error(error.message || '删除失败，请稍后重试')
  }
}

onMounted(fetchMembers)
</script>

<template>
  <div class="page members-page">
    <header class="page-header">
      <div>
        <p class="page-kicker">会员运营</p>
        <h1 class="page-title">会员档案</h1>
        <p class="page-description">
          搜索与维护平台会员的基础资料、体质倾向和内容关注方向。
        </p>
      </div>
      <el-button type="primary" :icon="Plus" size="large" @click="openCreate">
        新建档案
      </el-button>
    </header>

    <section class="panel filter-panel">
      <div class="panel-body toolbar">
        <el-input
          v-model="query.keyword"
          class="keyword-input"
          :prefix-icon="Search"
          placeholder="搜索会员编号、名称、电话或关注项"
          clearable
          maxlength="50"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-model="query.status"
          class="filter-select"
          placeholder="全部状态"
          clearable
          @change="handleSearch"
        >
          <el-option
            v-for="item in MEMBER_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select
          v-model="query.constitutionType"
          class="filter-select wide"
          placeholder="全部体质倾向"
          clearable
          @change="handleSearch"
        >
          <el-option
            v-for="item in CONSTITUTION_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>
    </section>

    <el-alert
      v-if="loadError"
      class="load-alert"
      :title="loadError"
      type="error"
      show-icon
      :closable="false"
    >
      <template #default>
        <el-button link type="primary" @click="fetchMembers">重新加载</el-button>
      </template>
    </el-alert>

    <section class="panel table-panel">
      <div class="table-summary">
        <span>共 <strong>{{ total }}</strong> 条会员档案</span>
        <span class="summary-note">仅显示未删除记录</span>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        class="member-table"
        table-layout="fixed"
      >
        <el-table-column label="会员编号" width="160">
          <template #default="{ row }">
            <code class="member-no">{{ row.memberNo }}</code>
          </template>
        </el-table-column>

        <el-table-column label="会员" min-width="170">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="mini-avatar">{{ avatarInitial(row.displayName) }}</span>
              <div>
                <strong>{{ row.displayName }}</strong>
                <small>{{ GENDER_LABELS[row.gender] || '未填写' }} · {{ formatDate(row.birthDate) }}</small>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="联系电话" width="132">
          <template #default="{ row }">
            <span class="phone-value">{{ row.phone || '—' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="体质倾向" width="112">
          <template #default="{ row }">
            <span class="constitution-label">
              {{ CONSTITUTION_LABELS[row.constitutionType] || '未评估' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="调养关注" min-width="220">
          <template #default="{ row }">
            <div v-if="row.focusAreas?.length" class="focus-tags">
              <el-tag
                v-for="item in row.focusAreas.slice(0, 2)"
                :key="item"
                size="small"
                type="info"
                effect="plain"
              >
                {{ item }}
              </el-tag>
              <el-tooltip
                v-if="row.focusAreas.length > 2"
                :content="row.focusAreas.slice(2).join('、')"
                placement="top"
              >
                <span class="more-count">+{{ row.focusAreas.length - 2 }}</span>
              </el-tooltip>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="82">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 'ACTIVE' ? 'success' : 'info'"
              size="small"
              effect="light"
              round
            >
              {{ MEMBER_STATUS_LABELS[row.status] || row.status }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="更新时间" width="154">
          <template #default="{ row }">
            <span class="updated-value">{{ formatDateTime(row.updatedAt) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="126" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="EditPen" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" :icon="Delete" @click="removeMember(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty :image-size="82" description="暂无符合条件的会员档案" />
        </template>
      </el-table>

      <div class="pagination-wrap">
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
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新建会员档案' : '编辑会员档案'"
      width="min(720px, calc(100vw - 24px))"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form
        ref="formRef"
        :model="memberForm"
        :rules="rules"
        label-position="top"
        class="member-form"
        @submit.prevent="saveMember"
      >
        <div class="form-grid two-columns">
          <el-form-item label="姓名或显示名称" prop="displayName">
            <el-input v-model="memberForm.displayName" maxlength="30" placeholder="请输入名称" />
          </el-form-item>
          <el-form-item label="联系电话" prop="phone">
            <el-input v-model="memberForm.phone" maxlength="20" placeholder="选填" />
          </el-form-item>
        </div>

        <div class="form-grid two-columns">
          <el-form-item label="性别">
            <el-select v-model="memberForm.gender" class="full-width">
              <el-option
                v-for="item in GENDER_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="出生日期">
            <el-date-picker
              v-model="memberForm.birthDate"
              type="date"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              placeholder="选择日期"
              :disabled-date="(date) => date.getTime() > Date.now()"
              class="full-width"
            />
          </el-form-item>
        </div>

        <div class="form-grid two-columns">
          <el-form-item label="体质倾向">
            <el-select v-model="memberForm.constitutionType" class="full-width">
              <el-option
                v-for="item in CONSTITUTION_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="档案状态">
            <el-radio-group v-model="memberForm.status">
              <el-radio-button value="ACTIVE">正常</el-radio-button>
              <el-radio-button value="DISABLED">停用</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </div>

        <el-form-item label="调养关注">
          <el-select
            v-model="memberForm.focusAreas"
            multiple
            filterable
            allow-create
            default-first-option
            :reserve-keyword="false"
            :multiple-limit="8"
            class="full-width"
            placeholder="选择或输入关注主题"
          >
            <el-option
              v-for="item in FOCUS_AREA_SUGGESTIONS"
              :key="item"
              :label="item"
              :value="item"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="备注">
          <el-input
            v-model="memberForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            resize="vertical"
            placeholder="选填，最多 500 个字符"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMember">
          {{ dialogMode === 'create' ? '创建档案' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.members-page {
  max-width: 1420px;
}

.filter-panel {
  margin-bottom: 16px;
}

.keyword-input {
  width: 320px;
}

.filter-select {
  width: 142px;
}

.filter-select.wide {
  width: 166px;
}

.load-alert {
  margin-bottom: 16px;
}

.table-panel {
  overflow: hidden;
}

.table-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
  color: var(--ink-soft);
  border-bottom: 1px solid var(--line);
  font-size: 13px;
}

.table-summary strong {
  color: var(--primary);
  font-size: 16px;
}

.summary-note {
  color: var(--muted);
  font-size: 12px;
}

.member-table {
  width: 100%;
}

.member-no {
  color: var(--primary-dark);
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  font-weight: 700;
}

.name-cell {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 10px;
}

.mini-avatar {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 auto;
  place-items: center;
  color: var(--primary-dark);
  background: var(--primary-pale);
  border: 1px solid #cbe0d6;
  border-radius: 50%;
  font-family: var(--font-serif);
  font-size: 14px;
  font-weight: 700;
}

.name-cell strong,
.name-cell small {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.name-cell strong {
  color: var(--ink);
  font-size: 14px;
}

.name-cell small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 11px;
}

.phone-value,
.updated-value {
  color: var(--ink-soft);
  font-size: 12px;
}

.constitution-label {
  color: var(--ink);
  font-weight: 600;
}

.focus-tags {
  display: flex;
  align-items: center;
  gap: 5px;
}

.more-count {
  color: var(--muted);
  font-size: 12px;
  cursor: default;
}

.muted {
  color: var(--muted);
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  padding: 18px 20px 22px;
  border-top: 1px solid var(--line);
}

.form-grid {
  display: grid;
  gap: 0 16px;
}

.two-columns {
  grid-template-columns: 1fr 1fr;
}

.full-width {
  width: 100%;
}

@media (max-width: 900px) {
  .keyword-input {
    width: 100%;
  }

  .filter-select,
  .filter-select.wide {
    width: 100%;
  }

  .pagination-wrap {
    justify-content: center;
    overflow-x: auto;
  }
}

@media (max-width: 640px) {
  .two-columns {
    display: block;
  }

  .table-summary {
    align-items: flex-start;
    flex-direction: column;
    gap: 3px;
  }
}
</style>
