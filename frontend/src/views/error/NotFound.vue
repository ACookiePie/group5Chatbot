<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  router.push('/')
}
</script>

<template>
  <div class="error-page">
    <div class="error-card">
      <p class="error-kicker">404</p>
      <h1 class="error-title">页面不存在</h1>
      <p class="error-desc">地址可能输错了，或者这个页面已经被移除。</p>
      <div class="error-actions">
        <el-button type="primary" @click="goHome">返回首页</el-button>
      </div>
    </div>
  </div>
</template>