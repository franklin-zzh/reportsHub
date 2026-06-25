<template>
  <div class="login-page">
    <!-- 左侧品牌区域 -->
    <div class="brand-section">
      <div class="brand-content">
        <div class="brand-logo">
          <el-icon :size="24"><Plus /></el-icon>
          <span>富玛特生物科技有限公司</span>
        </div>
        <h1 class="brand-title">先声订单合作</h1>
      </div>
      <div class="brand-footer">
        <span>© 2026 富玛特生物</span>
      </div>
    </div>
    
    <!-- 右侧登录区域 -->
    <div class="login-section">
      <div class="login-form-wrapper">
        <div class="login-header">
          <h2>登录</h2>
          <p class="login-subtitle">请输入您的账号信息</p>
        </div>
        
        <el-form
          :model="form"
          :rules="rules"
          ref="formRef"
          label-position="top"
          @keyup.enter.native="handleSubmit"
          class="login-form"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              clearable
              autocomplete="username"
              :prefix-icon="User"
              size="large"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              show-password
              autocomplete="current-password"
              :prefix-icon="Lock"
              size="large"
            />
          </el-form-item>
          <el-form-item>
            <el-button
              type="primary"
              :loading="auth.loading"
              class="login-btn"
              @click="handleSubmit"
            >
              登录
            </el-button>
          </el-form-item>
        </el-form>
        
        <div class="login-footer">
          <span>遇到问题？<a href="javascript:void(0)">联系系统管理员</a></span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '../store/authStore.js'
import { User, Lock, Plus } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const formRef = ref(null)
const form = reactive({
  username: '',
  password: '',
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const handleSubmit = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    const ok = await auth.login(form)
    if (ok) {
      const redirect = route.query.redirect || '/orders'
      router.replace(redirect)
    }
  })
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
}

/* 左侧品牌区域 */
.brand-section {
  flex: 0 0 55%;
  background: linear-gradient(135deg, #1e293b 0%, #0f172a 100%);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 40px;
  color: #fff;
}

.brand-content {
  padding-top: 20px;
}

.brand-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.9);
  padding: 8px 16px;
  background: rgba(255, 255, 255, 0.1);
  border-radius: 8px;
  width: fit-content;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.brand-title {
  font-size: 36px;
  font-weight: 700;
  margin-top: 40px;
  line-height: 1.3;
  color: #fff;
}

.brand-footer {
  color: rgba(255, 255, 255, 0.5);
  font-size: 13px;
}

/* 右侧登录区域 */
.login-section {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
  padding: 40px;
}

.login-form-wrapper {
  width: 100%;
  max-width: 360px;
}

.login-header {
  margin-bottom: 32px;
}

.login-header h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 600;
  color: #1e293b;
}

.login-subtitle {
  margin: 8px 0 0 0;
  color: #3b82f6;
  font-size: 14px;
}

.login-form {
  margin-bottom: 24px;
}

.login-form :deep(.el-form-item__label) {
  color: #374151;
  font-weight: 500;
}

.login-form :deep(.el-input__wrapper) {
  border-radius: 8px;
  box-shadow: 0 0 0 1px #e5e7eb;
}

.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #3b82f6;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.2), 0 0 0 1px #3b82f6;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  border-radius: 8px;
  background: #1e293b;
  border-color: #1e293b;
}

.login-btn:hover {
  background: #334155;
  border-color: #334155;
}

.login-footer {
  text-align: center;
  color: #6b7280;
  font-size: 13px;
}

.login-footer a {
  color: #3b82f6;
  text-decoration: none;
}

.login-footer a:hover {
  text-decoration: underline;
}

/* 移动端适配 */
@media (max-width: 900px) {
  .login-page {
    flex-direction: column;
  }
  
  .brand-section {
    flex: 0 0 auto;
    padding: 30px 24px;
  }
  
  .brand-title {
    font-size: 24px;
    margin-top: 20px;
  }
  
  .brand-footer {
    display: none;
  }
  
  .login-section {
    padding: 30px 24px;
  }
}

@media (max-width: 480px) {
  .brand-section {
    padding: 24px 20px;
  }
  
  .brand-title {
    font-size: 20px;
    margin-top: 16px;
  }
  
  .login-section {
    padding: 24px 20px;
  }
  
  .login-header h2 {
    font-size: 22px;
  }
}

/* 触摸优化 */
@media (hover: none) and (pointer: coarse) {
  .login-btn {
    min-height: 48px;
  }
  
  .login-form :deep(.el-input__inner) {
    min-height: 48px;
    font-size: 16px;
  }
}
</style>


