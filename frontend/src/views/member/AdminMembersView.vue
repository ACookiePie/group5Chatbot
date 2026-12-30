<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, EditPen, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { createMember, deleteMember, getMember, searchMembers, updateMember } from '@/api/member'
import { formatDateTime } from '@/utils/format'
import {
  GENDER_LABELS,
  GENDER_OPTIONS,
  MEMBER_LEVEL_OPTIONS,
  MEMBER_TAG_SUGGESTIONS,
} from '@/utils/labels'

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)

const query = reactive({
  keyword: '',
  gender: '',
  level: '',
  page: 1,
  size: 20,
})

const dialogVisible = ref(false)
const dialogMode = ref('create')
const editingId = ref(null)
const editLoadingId = ref(null)
const saving = ref(false)
const formRef = ref()
let editRequestSeq = 0

const emptyForm = () => ({
  name: '',
  phone: '',
  gender: '',
  age: null,
  level: '普通',
  tags: [],
  remark: '',
})

const memberForm = reactive(emptyForm())

const rules = {
  name: [
    { required: true, message: '请输入会员姓名', trigger: 'blur' },
    { min: 2, max: 50, message: '姓名长度为 2-50 个字符', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的 11 位手机号', trigger: 'blur' },
  ],
}

function assignForm(source) {
  Object.assign(memberForm, emptyForm(), {
    name: source.name || '',
    phone: source.phone || '',
    gender: source.gender || '',
    age: source.age ?? null,
    level: source.level || '普通',
    tags: [...(source.tags || [])],
    remark: source.remark || '',
  })
}

async function fetchMembers() {
  loading.value = true
  loadError.value = ''
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    if (query.gender) params.gender = query.gender
    if (query.level) params.level = query.level
    const page = await searchMembers(params)
    rows.value = page.list || []
    total.value = page.total || 0
    query.page = page.page || query.page
    query.size = page.size || query.size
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
  query.gender = ''
  query.level = ''
  query.page = 1
  query.size = 20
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
  editRequestSeq += 1
  editLoadingId.value = null
  dialogMode.value = 'create'
  editingId.value = null
  assignForm(emptyForm())
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

async function openEdit(row) {
  const seq = ++editRequestSeq
  const targetId = row.id
  editLoadingId.value = targetId
  try {
    const detail = await getMember(targetId)
    if (seq !== editRequestSeq || (detail?.id != null && detail.id !== targetId)) return
    dialogMode.value = 'edit'
    editingId.value = targetId
    assignForm(detail)
    dialogVisible.value = true
    formRef.value?.clearValidate()
  } catch {
    // 公共请求层已统一展示错误信息。
  } finally {
    if (seq === editRequestSeq) editLoadingId.value = null
  }
}

async function saveMember() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (memberForm.tags.some((item) => item.includes(','))) {
    ElMessage.warning('单个标签不能包含英文逗号')
    return
  }
  const payload = {
    name: memberForm.name.trim(),
    phone: memberForm.phone.trim(),
    gender: memberForm.gender || '',
    age: memberForm.age,
    level: (memberForm.level || '普通').trim(),
    tags: memberForm.tags.map((item) => item.trim()).filter(Boolean),
    remark: memberForm.remark.trim(),
  }
  saving.value = true
  const mode = dialogMode.value
  const memberId = editingId.value
  try {
    if (mode === 'create') {
      await createMember(payload)
      ElMessage.success('会员档案已创建')
      query.page = 1
    } else {
      if (memberId == null) return
      await updateMember(memberId, payload)
      ElMessage.success('会员档案已更新')
    }
    dialogVisible.value = false
    await fetchMembers()
  } catch {
    // 公共请求层已统一展示错误信息。
  } finally {
    saving.value = false
  }
}

async function removeMember(row) {
  editRequestSeq += 1
  editLoadingId.value = null
  try {
    await ElMessageBox.confirm(
      `删除后将不再显示会员“${row.name}”的档案，该手机号可重新建档。`,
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
    if (rows.value.length === 1 && query.page > 1) query.page -= 1
    await fetchMembers()
  } catch {
    // 公共请求层已统一展示错误信息。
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
        <p class="page-description">搜索与维护会员的基础资料、等级、标签和备注，供门店服务与管理员 AI 查询使用。</p>
      </div>
      <el-button type="primary" :icon="Plus" size="large" @click="openCreate">新建档案</el-button>
    </header>

    <section class="panel filter-panel">
      <div class="panel-body toolbar">
        <el-input
          v-model="query.keyword"
          class="keyword-input"
          :prefix-icon="Search"
          placeholder="搜索姓名、手机号、标签或备注"
          clearable
          maxlength="50"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select v-model="query.gender" class="filter-select" placeholder="全部性别" clearable @change="handleSearch">
          <el-option v-for="item in GENDER_OPTIONS.filter((item) => item.value)" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.level" class="filter-select" placeholder="全部等级" clearable @change="handleSearch">
          <el-option v-for="item in MEMBER_LEVEL_OPTIONS" :key="item" :label="item" :value="item" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>
    </section>

    <el-alert v-if="loadError" class="load-alert" :title="loadError" type="error" show-icon :closable="false">
      <template #default>
        <el-button link type="primary" @click="fetchMembers">重新加载</el-button>
      </template>
    </el-alert>

    <section class="panel table-panel">
      <div class="table-summary">
        <span>共 <strong>{{ total }}</strong> 条会员档案</span>
        <span class="summary-note">仅显示未删除记录</span>
      </div>

      <el-table v-loading="loading" :data="rows" row-key="id" class="member-table" table-layout="fixed">
        <el-table-column label="会员" min-width="160">
          <template #default="{ row }">
            <div class="name-cell">
              <span class="mini-avatar">{{ (row.name || '会').slice(0, 1) }}</span>
              <div>
                <strong>{{ row.name }}</strong>
                <small>{{ GENDER_LABELS[row.gender] || row.gender || '未填写' }}<template v-if="row.age != null"> · {{ row.age }} 岁</template></small>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="手机号" width="142">
          <template #default="{ row }"><span class="phone-value">{{ row.phone }}</span></template>
        </el-table-column>

        <el-table-column label="等级" width="90">
          <template #default="{ row }">
            <el-tag :type="row.level === '金卡' || row.level === '重点' ? 'warning' : 'success'" size="small" effect="light" round>
              {{ row.level || '普通' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="标签" min-width="210">
          <template #default="{ row }">
            <div v-if="row.tags?.length" class="focus-tags">
              <el-tag v-for="item in row.tags.slice(0, 2)" :key="item" size="small" type="info" effect="plain">{{ item }}</el-tag>
              <el-tooltip v-if="row.tags.length > 2" :content="row.tags.slice(2).join('、')" placement="top">
                <span class="more-count">+{{ row.tags.length - 2 }}</span>
              </el-tooltip>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>

        <el-table-column label="备注" min-width="180" show-overflow-tooltip>
          <template #default="{ row }"><span class="remark-value">{{ row.remark || '—' }}</span></template>
        </el-table-column>

        <el-table-column label="更新时间" width="154">
          <template #default="{ row }"><span class="updated-value">{{ formatDateTime(row.updateTime) }}</span></template>
        </el-table-column>

        <el-table-column label="操作" width="126" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              :icon="EditPen"
              :loading="editLoadingId === row.id"
              :disabled="editLoadingId != null && editLoadingId !== row.id"
              @click="openEdit(row)"
            >编辑</el-button>
            <el-button link type="danger" :icon="Delete" @click="removeMember(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty><el-empty :image-size="82" description="暂无符合条件的会员档案" /></template>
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
      <el-form ref="formRef" :model="memberForm" :rules="rules" label-position="top" @submit.prevent="saveMember">
        <div class="form-grid two-columns">
          <el-form-item label="会员姓名" prop="name">
            <el-input v-model="memberForm.name" maxlength="50" placeholder="请输入姓名" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="memberForm.phone" maxlength="11" placeholder="11 位手机号" />
          </el-form-item>
        </div>

        <div class="form-grid three-columns">
          <el-form-item label="性别">
            <el-select v-model="memberForm.gender" class="full-width">
              <el-option v-for="item in GENDER_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="年龄">
            <el-input-number v-model="memberForm.age" :min="0" :max="150" controls-position="right" class="full-width" placeholder="选填" />
          </el-form-item>
          <el-form-item label="会员等级">
            <el-select v-model="memberForm.level" filterable allow-create default-first-option class="full-width">
              <el-option v-for="item in MEMBER_LEVEL_OPTIONS" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item label="会员标签">
          <el-select
            v-model="memberForm.tags"
            multiple
            filterable
            allow-create
            default-first-option
            :reserve-keyword="false"
            :multiple-limit="10"
            class="full-width"
            placeholder="选择或输入标签，最多 10 个"
          >
            <el-option v-for="item in MEMBER_TAG_SUGGESTIONS" :key="item" :label="item" :value="item" />
          </el-select>
          <p class="field-note">标签用于检索和运营分类，单个标签不超过 20 个字符。</p>
        </el-form-item>

        <el-form-item label="备注">
          <el-input v-model="memberForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit resize="vertical" placeholder="选填，最多 500 个字符" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMember">{{ dialogMode === 'create' ? '创建档案' : '保存修改' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.members-page { max-width: 1420px; }
.filter-panel { margin-bottom: 16px; }
.keyword-input { width: 320px; }
.filter-select { width: 142px; }
.load-alert { margin-bottom: 16px; }
.table-panel { overflow: hidden; }
.table-summary { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 16px 20px; color: var(--ink-soft); border-bottom: 1px solid var(--line); font-size: 13px; }
.table-summary strong { color: var(--primary); font-size: 16px; }
.summary-note { color: var(--muted); font-size: 12px; }
.member-table { width: 100%; }
.name-cell { display: flex; min-width: 0; align-items: center; gap: 10px; }
.mini-avatar { display: grid; width: 32px; height: 32px; flex: 0 0 auto; place-items: center; color: var(--primary-dark); background: var(--primary-pale); border: 1px solid var(--primary-line); border-radius: 50%; font-family: var(--font-serif); font-size: 14px; font-weight: 700; }
.name-cell strong, .name-cell small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.name-cell strong { color: var(--ink); font-size: 14px; }
.name-cell small { margin-top: 2px; color: var(--muted); font-size: 11px; }
.phone-value, .updated-value { color: var(--ink-soft); font-size: 12px; }
.focus-tags { display: flex; align-items: center; gap: 5px; }
.more-count { color: var(--muted); font-size: 12px; cursor: default; }
.remark-value { color: var(--ink-soft); }
.muted { color: var(--muted); }
.pagination-wrap { display: flex; justify-content: flex-end; padding: 18px 20px 22px; border-top: 1px solid var(--line); }
.form-grid { display: grid; gap: 0 16px; }
.two-columns { grid-template-columns: 1fr 1fr; }
.three-columns { grid-template-columns: 1fr 1fr 1fr; }
.full-width { width: 100%; }
@media (max-width: 900px) {
  .keyword-input, .filter-select { width: 100%; }
  .pagination-wrap { justify-content: center; overflow-x: auto; }
}
@media (max-width: 640px) {
  .two-columns, .three-columns { display: block; }
  .table-summary { align-items: flex-start; flex-direction: column; gap: 3px; }
}
</style>
