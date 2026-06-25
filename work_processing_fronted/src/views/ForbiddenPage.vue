<template>
  <div class="forbidden-page">
    <el-result
      icon="warning"
      title="无访问权限"
      sub-title="您没有访问当前页面的权限，如需开通请联系管理员。"
    >
      <template #extra>
        <el-button type="primary" @click="goHome">返回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/authStore.js'

const router = useRouter()
const auth = useAuthStore()

const goHome = async () => {
  await auth.logout()
  router.replace('/login')
}
</script>

<style scoped>
.forbidden-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f3f4f6;
}
</style>


