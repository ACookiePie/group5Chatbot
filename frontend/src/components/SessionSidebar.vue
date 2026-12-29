<template>
  <aside class="session-sidebar">
    <div class="sidebar-header">
      <el-button type="primary" :loading="creating" @click="onCreate">新建会话</el-button>
      <el-input v-model="keyword" placeholder="搜索会话标题" clearable />
    </div>

    <el-tabs v-model="activeTab" class="scope-tabs" @tab-change="onTabChange">
      <el-tab-pane label="进行中" name="0" />
      <el-tab-pane label="已归档" name="1" />
    </el-tabs>

    <div v-if="error" class="state-box">
      <ErrorState text="会话列表加载失败" @retry="fetchList" />
    </div>
    <div v-else-if="loading && !list.length" class="state-box">
      <el-skeleton :rows="4" animated />
    </div>
    <div v-else-if="!list.length" class="state-box">
      <EmptyState :text="activeTab === '1' ? '暂无归档会话' : '暂无会话，点击上方新建'" />
    </div>
    <ul v-else v-loading="loading" class="session-list">
      <li
        v-for="item in list"
        :key="item.id"
        :class="['session-item', { active: item.id === activeId }]"
        @click="emit('select', item)"
      >
        <div class="item-main">
          <div class="item-title-row">
            <el-tag v-if="item.pinned" size="small" type="danger" effect="plain">置顶</el-tag>
            <span class="item-title" :title="item.title">{{ item.title }}</span>
          </div>
          <div class="item-meta">
            <span>{{ item.model || '默认模型' }}</span>
            <span>{{ item.updateTime }}</span>
          </div>
        </div>
        <div class="item-actions" @click.stop>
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

async function fetchList() {
  loading.value = true
  error.value = false
  try {
    const data = await listSessions({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
      archived: Number(activeTab.value),
    })
    list.value = data.list || []
    total.value = data.total || 0
  } catch (e) {
    error.value = true
  } finally {
    loading.value = false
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

<style scoped>
.session-sidebar {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 320px;
  padding: 12px;
  border-right: 1px solid var(--el-border-color);
  box-sizing: border-box;
}
.sidebar-header {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.scope-tabs {
  margin-top: -4px;
}
.state-box {
  padding: 8px 0;
}
.session-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-height: 80px;
}
.session-item {
  padding: 10px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.15s, border-color 0.15s;
}
.session-item:hover {
  border-color: var(--el-color-primary-light-5);
}
.session-item.active {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}
.item-title-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.item-title {
  flex: 1;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.item-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.item-actions {
  display: flex;
  flex-wrap: wrap;
  margin-top: 4px;
}
</style>
