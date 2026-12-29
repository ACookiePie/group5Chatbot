<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  router.push('/')
}

function goBack() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/')
  }
}
</script>

<template>
  <div class="error-page">
    <div class="error-card">
      <p class="error-kicker error-kicker--warn">403</p>
      <h1 class="error-title">无权限访问该页面</h1>
      <p class="error-desc">当前账号没有查看这个页面的权限，如需使用请联系管理员。</p>
      <div class="error-actions">
        <el-button type="primary" @click="goHome">返回首页</el-button>
        <el-button @click="goBack">返回上一页</el-button>
      </div>
    </div>
  </div>
</template>