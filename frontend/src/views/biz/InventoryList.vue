<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, EditPen, Plus, Refresh, Search } from '@element-plus/icons-vue'
import {
  createInventoryFlow,
  createInventoryItem,
  deleteInventoryItem,
  listInventory,
  listInventoryFlows,
  updateInventoryItem,
} from '@/api/inventory'
import { formatDateTime } from '@/utils/format'

const FLOW_TYPE_LABELS = { IN: '入库', OUT: '出库', ADJUST: '盘点调整' }
const FLOW_TYPE_TAG = { IN: 'success', OUT: 'warning', ADJUST: 'primary' }

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const query = reactive({ keyword: '', status: '', lowStockOnly: false, page: 1, size: 20 })

const itemOptions = ref([])

async function fetchItems() {
  loading.value = true
  loadError.value = ''
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword.trim()) params.keyword = query.keyword.trim()
    if (query.status !== '' && query.status !== null && query.status !== undefined) params.status = query.status
    if (query.lowStockOnly) params.lowStockOnly = true
    const page = await listInventory(params)
    rows.value = page.list || []
    total.value = page.total || 0
    query.page = page.page || query.page
    query.size = page.size || query.size
  } catch (error) {
    loadError.value = error.message || '库存列表加载失败'
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function fetchItemOptions() {
  try {
    const page = await listInventory({ page: 1, size: 100 })
    itemOptions.value = page.list || []
  } catch {
    itemOptions.value = []
  }
}

function handleSearch() {
  query.page = 1
  fetchItems()
}

function resetQuery() {
  query.keyword = ''
  query.status = ''
  query.lowStockOnly = false
  query.page = 1
  query.size = 20
  fetchItems()
}

function handlePageChange(page) {
  query.page = page
  fetchItems()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  fetchItems()
}

const itemDialogVisible = ref(false)
const itemDialogMode = ref('create')
const editingItemId = ref(null)
const savingItem = ref(false)
const itemFormRef = ref()
const itemForm = reactive({
  name: '',
  spec: '',
  unit: 'g',
  quantity: 0,
  safeStock: 0,
  location: '',
  status: 1,
})
const itemRules = {
  name: [{ required: true, message: '请输入药材名', trigger: 'blur' }],
  safeStock: [{ required: true, message: '请输入安全库存', trigger: 'change' }],
}

function resetItemForm() {
  itemForm.name = ''
  itemForm.spec = ''
  itemForm.unit = 'g'
  itemForm.quantity = 0
  itemForm.safeStock = 0
  itemForm.location = ''
  itemForm.status = 1
}

function openCreateItem() {
  itemDialogMode.value = 'create'
  editingItemId.value = null
  resetItemForm()
  itemDialogVisible.value = true
  itemFormRef.value?.clearValidate()
}

function openEditItem(row) {
  itemDialogMode.value = 'edit'
  editingItemId.value = row.id
  itemForm.name = row.name || ''
  itemForm.spec = row.spec || ''
  itemForm.unit = row.unit || 'g'
  itemForm.quantity = Number(row.quantity || 0)
  itemForm.safeStock = Number(row.safeStock || 0)
  itemForm.location = row.location || ''
  itemForm.status = row.status ?? 1
  itemDialogVisible.value = true
  itemFormRef.value?.clearValidate()
}

async function saveItem() {
  const valid = await itemFormRef.value.validate().catch(() => false)
  if (!valid) return
  savingItem.value = true
  try {
    const payload = {
      name: itemForm.name.trim(),
      spec: itemForm.spec.trim(),
      unit: itemForm.unit.trim() || 'g',
      safeStock: itemForm.safeStock,
      location: itemForm.location.trim(),
      status: itemForm.status,
    }
    if (itemDialogMode.value === 'create') {
      payload.quantity = itemForm.quantity
      await createInventoryItem(payload)
      ElMessage.success('库存条目已创建')
      query.page = 1
    } else {
      await updateInventoryItem(editingItemId.value, payload)
      ElMessage.success('库存条目已更新')
    }
    itemDialogVisible.value = false
    await Promise.all([fetchItems(), fetchItemOptions()])
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    savingItem.value = false
  }
}

async function removeItem(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.name}${row.spec ? ` / ${row.spec}` : ''}」吗？删除后不可恢复。`,
      '删除库存条目',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
    await deleteInventoryItem(row.id)
    ElMessage.success('库存条目已删除')
    if (rows.value.length === 1 && query.page > 1) query.page -= 1
    await Promise.all([fetchItems(), fetchItemOptions()])
  } catch {
    // 取消或请求失败
  }
}

const flowDialogVisible = ref(false)
const savingFlow = ref(false)
const flowFormRef = ref()
const flowForm = reactive({ itemId: null, flowType: 'OUT', quantity: null, remark: '' })
const flowRules = {
  itemId: [{ required: true, message: '请选择库存条目', trigger: 'change' }],
  flowType: [{ required: true, message: '请选择流水类型', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'change' }],
}
const currentFlowItem = ref(null)

function openFlowDialog(row) {
  flowForm.itemId = row?.id ?? null
  flowForm.flowType = 'OUT'
  flowForm.quantity = null
  flowForm.remark = ''
  currentFlowItem.value = row || null
  flowDialogVisible.value = true
  flowFormRef.value?.clearValidate()
}

function onFlowItemChange(value) {
  currentFlowItem.value = itemOptions.value.find((item) => item.id === value) || null
}

async function saveFlow() {
  const valid = await flowFormRef.value.validate().catch(() => false)
  if (!valid) return
  const quantity = Number(flowForm.quantity)
  if (!Number.isFinite(quantity) || quantity === 0) {
    ElMessage.warning(flowForm.flowType === 'ADJUST' ? '盘点调整数量不能为 0' : '数量必须大于 0')
    return
  }
  if (flowForm.flowType !== 'ADJUST' && quantity <= 0) {
    ElMessage.warning('入库/出库数量必须大于 0')
    return
  }
  savingFlow.value = true
  try {
    await createInventoryFlow({
      itemId: flowForm.itemId,
      flowType: flowForm.flowType,
      quantity,
      remark: flowForm.remark.trim(),
    })
    ElMessage.success('库存流水已记录')
    flowDialogVisible.value = false
    flowQuery.page = 1
    await Promise.all([fetchItems(), fetchItemOptions(), fetchFlows()])
  } catch {
    // 公共请求层已统一展示错误信息
  } finally {
    savingFlow.value = false
  }
}

const flowLoading = ref(false)
const flowError = ref('')
const flows = ref([])
const flowTotal = ref(0)
const flowQuery = reactive({ itemId: '', flowType: '', dateRange: [], page: 1, size: 20 })

async function fetchFlows() {
  flowLoading.value = true
  flowError.value = ''
  try {
    const params = { page: flowQuery.page, size: flowQuery.size }
    if (flowQuery.itemId) params.itemId = flowQuery.itemId
    if (flowQuery.flowType) params.flowType = flowQuery.flowType
    if (Array.isArray(flowQuery.dateRange) && flowQuery.dateRange.length === 2) {
      params.dateStart = flowQuery.dateRange[0]
      params.dateEnd = flowQuery.dateRange[1]
    }
    const page = await listInventoryFlows(params)
    flows.value = page.list || []
    flowTotal.value = page.total || 0
    flowQuery.page = page.page || flowQuery.page
    flowQuery.size = page.size || flowQuery.size
  } catch (error) {
    flowError.value = error.message || '库存流水加载失败'
    flows.value = []
    flowTotal.value = 0
  } finally {
    flowLoading.value = false
  }
}

function searchFlows() {
  flowQuery.page = 1
  fetchFlows()
}

function resetFlowQuery() {
  flowQuery.itemId = ''
  flowQuery.flowType = ''
  flowQuery.dateRange = []
  flowQuery.page = 1
  flowQuery.size = 20
  fetchFlows()
}

function handleFlowPageChange(page) {
  flowQuery.page = page
  fetchFlows()
}

function handleFlowSizeChange(size) {
  flowQuery.size = size
  flowQuery.page = 1
  fetchFlows()
}

onMounted(async () => {
  await Promise.all([fetchItems(), fetchItemOptions(), fetchFlows()])
})
</script>

<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-kicker">门店库存</div>
        <h1 class="page-title">库存管理</h1>
        <p class="page-description">库存数量由流水驱动，出库与负向盘点调整不能使库存小于 0；低库存条目（当前数量 ≤ 安全库存）会标红提示。</p>
      </div>
      <div class="inline-actions">
        <el-button type="primary" :icon="Plus" @click="openCreateItem">新增条目</el-button>
      </div>
    </div>

    <section class="panel">
      <div class="panel-header">
        <span class="panel-title">库存条目</span>
        <span class="field-note">共 {{ total }} 条</span>
      </div>
      <div class="panel-body">
        <el-form :inline="true" class="filter-bar" @submit.prevent>
          <el-form-item label="药材">
            <el-input v-model="query.keyword" class="filter-input" placeholder="药材名或规格" clearable @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" class="filter-select-sm" clearable placeholder="全部">
              <el-option label="正常" :value="1" />
              <el-option label="停用" :value="0" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-checkbox v-model="query.lowStockOnly">仅看低库存</el-checkbox>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <ErrorState v-if="loadError" :text="loadError" @retry="fetchItems" />
        <template v-else>
          <el-table v-loading="loading" :data="rows" row-key="id" stripe>
            <el-table-column label="药材" min-width="150">
              <template #default="{ row }">
                <strong>{{ row.name }}</strong>
                <div class="field-note">{{ row.spec || '—' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="当前数量" min-width="130">
              <template #default="{ row }">
                <span :class="{ 'low-stock-text': row.lowStock }">{{ row.quantity }} {{ row.unit }}</span>
                <el-tag v-if="row.lowStock" type="danger" size="small" class="tag-gap">低库存</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="安全库存" min-width="110">
              <template #default="{ row }">{{ row.safeStock }} {{ row.unit }}</template>
            </el-table-column>
            <el-table-column prop="location" label="存放位置" min-width="110">
              <template #default="{ row }">{{ row.location || '—' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">
                  {{ row.status === 1 ? '正常' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openFlowDialog(row)">记流水</el-button>
                <el-button link type="primary" :icon="EditPen" @click="openEditItem(row)">编辑</el-button>
                <el-button link type="danger" :icon="Delete" @click="removeItem(row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty><EmptyState text="暂无库存条目" /></template>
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

    <section class="panel section-gap">
      <div class="panel-header">
        <span class="panel-title">库存流水</span>
        <span class="field-note">流水只增不改，共 {{ flowTotal }} 条</span>
      </div>
      <div class="panel-body">
        <el-form :inline="true" class="filter-bar" @submit.prevent>
          <el-form-item label="条目">
            <el-select v-model="flowQuery.itemId" class="filter-input" filterable clearable placeholder="全部条目">
              <el-option v-for="item in itemOptions" :key="item.id" :label="`${item.name}${item.spec ? ` / ${item.spec}` : ''}`" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="flowQuery.flowType" class="filter-select-sm" clearable placeholder="全部类型">
              <el-option v-for="(label, value) in FLOW_TYPE_LABELS" :key="value" :label="label" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="时间">
            <el-date-picker v-model="flowQuery.dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" clearable />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="searchFlows">查询</el-button>
            <el-button :icon="Refresh" @click="resetFlowQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <ErrorState v-if="flowError" :text="flowError" @retry="fetchFlows" />
        <template v-else>
          <el-table v-loading="flowLoading" :data="flows" row-key="id" stripe>
            <el-table-column prop="createTime" label="时间" min-width="170" />
            <el-table-column label="药材" min-width="130">
              <template #default="{ row }">{{ row.itemName }}</template>
            </el-table-column>
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag :type="FLOW_TYPE_TAG[row.flowType] || 'info'" size="small" effect="plain">
                  {{ FLOW_TYPE_LABELS[row.flowType] || row.flowType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="数量变化" min-width="150">
              <template #default="{ row }">
                <span :class="{ 'low-stock-text': Number(row.changeQty) < 0 }">{{ row.beforeQty }} → {{ row.afterQty }}</span>
                <span class="field-note">（{{ Number(row.changeQty) > 0 ? '+' : '' }}{{ row.changeQty }}）</span>
              </template>
            </el-table-column>
            <el-table-column prop="operatorName" label="操作人" min-width="100" />
            <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
            <template #empty><EmptyState text="暂无库存流水" /></template>
          </el-table>
          <div v-if="flowTotal > 0" class="pagination-wrap">
            <el-pagination
              v-model:current-page="flowQuery.page"
              v-model:page-size="flowQuery.size"
              :page-sizes="[10, 20, 50]"
              :total="flowTotal"
              layout="total, sizes, prev, pager, next"
              background
              @current-change="handleFlowPageChange"
              @size-change="handleFlowSizeChange"
            />
          </div>
        </template>
      </div>
    </section>

    <el-dialog
      v-model="itemDialogVisible"
      :title="itemDialogMode === 'create' ? '新增库存条目' : '编辑库存条目'"
      width="min(620px, calc(100vw - 24px))"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-position="top" @submit.prevent="saveItem">
        <div class="form-grid-2">
          <el-form-item label="药材名" prop="name">
            <el-input v-model="itemForm.name" maxlength="100" placeholder="例如 黄芪" />
          </el-form-item>
          <el-form-item label="规格">
            <el-input v-model="itemForm.spec" maxlength="100" placeholder="例如 饮片" />
          </el-form-item>
          <el-form-item label="单位">
            <el-input v-model="itemForm.unit" maxlength="20" placeholder="g / 盒 / 瓶" />
          </el-form-item>
          <el-form-item :label="itemDialogMode === 'create' ? '初始数量' : '当前数量（只读）'">
            <el-input-number
              v-model="itemForm.quantity"
              class="full-width"
              :min="0"
              :precision="2"
              :step="1"
              :disabled="itemDialogMode === 'edit'"
              controls-position="right"
            />
            <div v-if="itemDialogMode === 'edit'" class="field-note">数量只能通过出入库或盘点流水修改</div>
          </el-form-item>
          <el-form-item label="安全库存" prop="safeStock">
            <el-input-number v-model="itemForm.safeStock" class="full-width" :min="0" :precision="2" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item label="存放位置">
            <el-input v-model="itemForm.location" maxlength="50" placeholder="例如 药柜A" />
          </el-form-item>
        </div>
        <el-form-item label="状态">
          <el-switch v-model="itemForm.status" :active-value="1" :inactive-value="0" active-text="正常" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingItem" @click="saveItem">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="flowDialogVisible"
      title="记录库存流水"
      width="min(560px, calc(100vw - 24px))"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="flowFormRef" :model="flowForm" :rules="flowRules" label-position="top" @submit.prevent="saveFlow">
        <el-form-item label="库存条目" prop="itemId">
          <el-select v-model="flowForm.itemId" class="full-width" filterable placeholder="请选择库存条目" @change="onFlowItemChange">
            <el-option v-for="item in itemOptions" :key="item.id" :label="`${item.name}${item.spec ? ` / ${item.spec}` : ''}`" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="currentFlowItem" label="当前库存">
          <span :class="{ 'low-stock-text': currentFlowItem.lowStock }">
            {{ currentFlowItem.quantity }} {{ currentFlowItem.unit }}
          </span>
          <span class="field-note">（安全库存 {{ currentFlowItem.safeStock }} {{ currentFlowItem.unit }}）</span>
        </el-form-item>
        <el-form-item label="流水类型" prop="flowType">
          <el-radio-group v-model="flowForm.flowType">
            <el-radio-button value="IN">入库</el-radio-button>
            <el-radio-button value="OUT">出库</el-radio-button>
            <el-radio-button value="ADJUST">盘点调整</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="flowForm.flowType === 'ADJUST' ? '调整差值（可正可负）' : '数量'" prop="quantity">
          <el-input-number v-model="flowForm.quantity" class="full-width" :precision="2" :step="1" controls-position="right" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="flowForm.remark" type="textarea" :rows="3" maxlength="255" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="flowDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingFlow" @click="saveFlow">保存流水</el-button>
      </template>
    </el-dialog>
  </div>
</template>
