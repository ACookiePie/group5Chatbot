<template>
  <aside class="session-sidebar">
    <div class="session-header">
      <el-button type="primary" :loading="creating" @click="onCreate">新建会话</el-button>
      <el-input v-model="keyword" placeholder="搜索会话标题" clearable />
    </div>

    <el-tabs v-model="activeTab" class="session-tabs" @tab-change="onTabChange">
      <el-tab-pane label="进行中" name="0" />
      <el-tab-pane label="已归档" name="1" />
    </el-tabs>

    <div v-if="error" class="session-state">
      <ErrorState text="会话列表加载失败" @retry="fetchList" />
    </div>
    <div v-else-if="loading && !list.length" class="session-state">
      <el-skeleton :rows="4" animated />
    </div>
    <div v-else-if="!list.length" class="session-state">
      <EmptyState :text="activeTab === '1' ? '暂无归档会话' : '暂无会话，点击上方新建'" />
    </div>
    <ul v-else v-loading="loading" class="session-list">
      <li
        v-for="item in list"
        :key="item.id"
        :class="['session-item', { 'is-active': item.id === activeId }]"
        @click="emit('select', item)"
      >
        <div class="session-item-main">
          <div class="session-item-title-row">
            <el-tag v-if="item.pinned" size="small" type="danger" effect="plain">置顶</el-tag>
            <span class="session-item-title" :title="item.title">{{ item.title }}</span>
          </div>
          <div class="session-item-meta">
            <span>{{ item.model || '默认模型' }}</span>
            <span>{{ item.updateTime }}</span>
          </div>
        </div>
        <div class="session-item-actions" @click.stop>
          <el-button link type="primary" size="small" @click="onRename(item)">重命名</el-button>
          <el-button link type="primary" size="small" @click="onTogglePin(item)">
            {{ item.pinned ? '取消置顶' : '置顶' }}
          </el-button>
          <el-button link type="info" size="small" @click="onToggleArchive(item)">
            {{ item.archived ? '取消归档' : '归档' }}
          </el-button>
          <el-button link type="danger" size="small" @click="onDelete(item)">删除</el-button>
        </div>
      </li>
    </ul>

    <AppPagination v-if="total > 0" :page="page" :size="size" :total="total" @change="onPageChange" />
  </aside>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppPagination from '@/components/AppPagination.vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import { createSession, deleteSession, listSessions, renameSession, updateSession } from '@/api/session'

const props = defineProps({
  activeId: { type: [Number, String], default: null },
})
const emit = defineEmits(['select', 'created', 'updated', 'deleted'])

const keyword = ref('')
const activeTab = ref('0')
const page = ref(1)
const size = ref(20)
const total = ref(0)
const list = ref([])
const loading = ref(false)
const error = ref(false)
const creating = ref(false)

let searchTimer = null
let listRequestSeq = 0

async function fetchList() {
  const requestSeq = ++listRequestSeq
  loading.value = true
  error.value = false
  try {
    const data = await listSessions({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
      archived: Number(activeTab.value),
    })
    if (requestSeq !== listRequestSeq) return
    list.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    if (requestSeq !== listRequestSeq) return
    error.value = true
  } finally {
    if (requestSeq === listRequestSeq) loading.value = false
  }
}

watch(keyword, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 1
    fetchList()
  }, 300)
})

function onTabChange() {
  page.value = 1
  fetchList()
}

function onPageChange({ page: p, size: s }) {
  page.value = p
  size.value = s
  fetchList()
}

async function onCreate() {
  creating.value = true
  try {
    const session = await createSession({})
    ElMessage.success('已新建会话')
    emit('created', session)
    emit('select', session)
    page.value = 1
    await fetchList()
  } catch (e) {
    // request.js 已统一提示
  } finally {
    creating.value = false
  }
}

async function onRename(item) {
  try {
    const { value } = await ElMessageBox.prompt('请输入新的会话标题（1-50 字）', '重命名会话', {
      inputValue: item.title,
      inputValidator: (val) => {
        const text = (val || '').trim()
        if (!text) return '标题不能为空'
        if (text.length > 50) return '标题不能超过 50 字'
        return true
      },
      confirmButtonText: '保存',
      cancelButtonText: '取消',
    })
    const updated = await renameSession(item.id, value.trim())
    ElMessage.success('已重命名')
    emit('updated', updated)
    await fetchList()
  } catch (e) {
    // 取消或请求失败
  }
}

async function onTogglePin(item) {
  try {
    const updated = await updateSession(item.id, { pinned: item.pinned ? 0 : 1 })
    ElMessage.success(updated.pinned ? '已置顶' : '已取消置顶')
    emit('updated', updated)
    await fetchList()
  } catch (e) {
    // request.js 已统一提示
  }
}

async function onToggleArchive(item) {
  try {
    const updated = await updateSession(item.id, { archived: item.archived ? 0 : 1 })
    ElMessage.success(updated.archived ? '已归档' : '已取消归档')
    emit('updated', updated)
    await fetchList()
  } catch (e) {
    // request.js 已统一提示
  }
}

async function onDelete(item) {
  try {
    await ElMessageBox.confirm(
      `确定删除会话「${item.title}」吗？删除后列表与消息历史不可见。`,
      '删除会话',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
    await deleteSession(item.id)
    ElMessage.success('已删除')
    emit('deleted', item.id)
    if (list.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await fetchList()
  } catch (e) {
    // 取消或请求失败
  }
}

onMounted(fetchList)

defineExpose({ refresh: fetchList })
</script>
