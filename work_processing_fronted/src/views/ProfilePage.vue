<template>
  <div class="profile-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">个人中心</h1>
        <p class="page-desc">管理您的账户信息和安全设置</p>
      </div>
    </div>

    <el-row :gutter="24">
      <el-col :span="8">
        <div class="profile-card">
          <div class="profile-header">
            <div class="avatar">{{ userInitial }}</div>
            <div class="info">
              <h3>{{ user.displayName || user.username }}</h3>
              <p>{{ user.username }}</p>
            </div>
          </div>
          <el-form
            ref="profileFormRef"
            :model="profileForm"
            :rules="profileRules"
            label-width="80px"
            class="mt16"
          >
            <el-form-item label="用户名">
              <el-input v-model="profileForm.username" disabled />
            </el-form-item>
            <el-form-item label="姓名" prop="displayName">
              <el-input v-model="profileForm.displayName" placeholder="请输入姓名" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
            </el-form-item>
            <el-form-item label="手机号" prop="mobile">
              <el-input v-model="profileForm.mobile" placeholder="请输入手机号" />
            </el-form-item>
            <el-form-item label="角色">
              <el-tag
                v-for="r in user.roles || []"
                :key="r.id"
                size="small"
                class="mr4"
              >
                {{ r.name }}
              </el-tag>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingProfile" @click="submitProfile">
                保存修改
              </el-button>
            </el-form-item>
          </el-form>
        </div>
      </el-col>

      <el-col :span="8">
        <div class="profile-card">
          <div class="card-header">修改密码</div>
          <el-form
            ref="pwdFormRef"
            :model="pwdForm"
            :rules="pwdRules"
            label-width="90px"
          >
            <el-form-item label="当前密码" prop="oldPassword">
              <el-input
                v-model="pwdForm.oldPassword"
                type="password"
                autocomplete="current-password"
              />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="pwdForm.newPassword"
                type="password"
                autocomplete="new-password"
              />
            </el-form-item>
            <el-form-item label="确认新密码" prop="confirmPassword">
              <el-input
                v-model="pwdForm.confirmPassword"
                type="password"
                autocomplete="new-password"
              />
            </el-form-item>
            <el-form-item>
              <el-button
                type="primary"
                :loading="saving"
                @click="submitPassword"
              >
                保存修改
              </el-button>
            </el-form-item>
          </el-form>
          <p class="hint">
            修改成功后会自动退出登录，请使用新密码重新登录。
          </p>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../store/authStore.js'
import { changePassword, updateProfile } from '../api/authApi.js'

const auth = useAuthStore()
const router = useRouter()

const user = computed(() => auth.user || {})

const profileFormRef = ref(null)
const savingProfile = ref(false)
const profileForm = reactive({
  username: '',
  displayName: '',
  email: '',
  mobile: '',
})

watch(
  user,
  (val) => {
    profileForm.username = val.username || ''
    profileForm.displayName = val.displayName || ''
    profileForm.email = val.email || ''
    profileForm.mobile = val.mobile || ''
  },
  { immediate: true }
)

const profileRules = {
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
}

const userInitial = computed(() => {
  const name = user.value.displayName || user.value.username || ''
  return name ? name[0].toUpperCase() : 'U'
})

const pwdFormRef = ref(null)
const saving = ref(false)
const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirm = (rule, value, callback) => {
  if (!value) {
    return callback(new Error('请再次输入新密码'))
  }
  if (value !== pwdForm.newPassword) {
    return callback(new Error('两次输入的密码不一致'))
  }
  return callback()
}

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度至少 6 位', trigger: 'blur' },
  ],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }],
}

const submitProfile = () => {
  profileFormRef.value.validate(async (valid) => {
    if (!valid) return
    savingProfile.value = true
    try {
      const payload = {
        displayName: profileForm.displayName,
        email: profileForm.email || null,
        mobile: profileForm.mobile || null,
      }
      const resp = await updateProfile(payload)
      const updatedUser = resp.data?.data
      if (updatedUser) {
        auth.user = updatedUser
        profileForm.displayName = updatedUser.displayName || ''
        profileForm.email = updatedUser.email || ''
        profileForm.mobile = updatedUser.mobile || ''
        ElMessage.success('基础信息已更新')
      } else {
        ElMessage.warning('更新成功但未获取到最新用户信息')
      }
    } catch (e) {
      ElMessage.error(e.response?.data?.msg || e.message || '更新失败')
    } finally {
      savingProfile.value = false
    }
  })
}

const submitPassword = () => {
  pwdFormRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      await changePassword({
        oldPassword: pwdForm.oldPassword,
        newPassword: pwdForm.newPassword,
      })
      ElMessage.success('密码修改成功，请重新登录')
      await auth.logout()
      router.replace('/login')
    } catch (e) {
      ElMessage.error(e.response?.data?.msg || e.message || '修改失败')
    } finally {
      saving.value = false
      pwdForm.oldPassword = ''
      pwdForm.newPassword = ''
      pwdForm.confirmPassword = ''
    }
  })
}
</script>

<style scoped>
.profile-page {
  padding: 24px;
  background: #f8fafc;
  min-height: calc(100vh - 60px);
}

.page-header {
  margin-bottom: 24px;
}

.page-title {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  color: #1e293b;
}

.page-desc {
  margin: 4px 0 0 0;
  font-size: 14px;
  color: #64748b;
}

.profile-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  padding: 24px;
}

.card-header {
  font-size: 16px;
  font-weight: 600;
  color: #1e293b;
  margin-bottom: 20px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f1f5f9;
}

.profile-header {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
}

.avatar {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  font-weight: 600;
}

.info h3 {
  margin: 0;
  font-size: 18px;
  color: #1e293b;
}

.info p {
  margin: 4px 0 0;
  color: #64748b;
  font-size: 13px;
}

.mt16 {
  margin-top: 16px;
}

.mr4 {
  margin-right: 4px;
}

.hint {
  margin-top: 12px;
  font-size: 12px;
  color: #64748b;
  background: #f8fafc;
  padding: 10px 12px;
  border-radius: 6px;
}

@media (max-width: 992px) {
  .profile-page :deep(.el-col) {
    margin-bottom: 16px;
  }
}

@media (max-width: 768px) {
  .profile-page { padding: 16px; }
}
</style>


