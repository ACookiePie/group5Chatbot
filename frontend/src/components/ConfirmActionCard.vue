<template>
  <el-card shadow="never" class="action-card">
    <div class="head">
      <span class="title">{{ proposal.title || proposal.actionType }}</span>
      <el-tag size="small" :type="statusType">{{ statusText }}</el-tag>
    </div>
    <el-descriptions :column="1" size="small" border>
      <el-descriptions-item v-for="(f, idx) in proposal.fields || []" :key="idx" :label="f.label">
        <span v-if="f.before !== undefined && f.before !== f.after">
          {{ f.before }} → {{ f.after }}
        </span>
        <span v-else>{{ f.value ?? f.after ?? '-' }}</span>
      </el-descriptions-item>
    </el-descriptions>
    <div v-if="proposal.expiresAt && editable" class="expire">
      请在 {{ proposal.expiresAt }} 前确认，过期自动失效
    </div>
    <div v-if="editable" class="ops">
      <el-button type="primary" size="small" :loading="busy" :disabled="busy" @click="emit('confirm', proposal.actionId)">确认执行</el-button>
      <el-button size="small" :disabled="busy" @click="emit('reject', proposal.actionId)">取消</el-button>
    </div>
  </el-card>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  proposal: { type: Object, required: true },
  status: { type: String, default: 'PROPOSED' },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['confirm', 'reject'])

const editable = computed(() => props.status === 'PROPOSED')

const statusText = computed(() => {
  const map = {
    PROPOSED: '待确认',
    CONFIRMED: '执行中',
    EXECUTED: '已执行',
    REJECTED: '已取消',
    EXPIRED: '已过期',
    FAILED: '执行失败',
    PROCESSED: '已处理',
  }
  return map[props.status] || props.status
})

const statusType = computed(() => {
  const map = {
    PROPOSED: 'warning',
    CONFIRMED: 'primary',
    EXECUTED: 'success',
    REJECTED: 'info',
    EXPIRED: 'info',
    FAILED: 'danger',
    PROCESSED: 'info',
  }
  return map[props.status] || 'info'
})
</script>

<style scoped>
.action-card .head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.action-card .title {
  font-weight: 600;
}
.action-card .expire {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.action-card .ops {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}
</style>