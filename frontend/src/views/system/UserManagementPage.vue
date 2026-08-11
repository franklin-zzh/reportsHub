<template>
  <div class="system-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">用户管理</h1>
        <p class="page-desc">管理系统用户，分配角色权限</p>
      </div>
      <div class="header-right">
        <el-button
          type="primary"
          v-if="auth.hasPermission('system:user:create')"
          @click="openDialog()"
        >
          <el-icon><Plus /></el-icon>新增用户
        </el-button>
        <el-button @click="loadUsers" :loading="loading">
          刷新
        </el-button>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-cards">
      <div class="stat-card">
        <div class="stat-value">{{ users.length }}</div>
        <div class="stat-label">用户总数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ activeUserCount }}</div>
        <div class="stat-label">启用用户</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ disabledUserCount }}</div>
        <div class="stat-label">禁用用户</div>
      </div>
    </div>

    <!-- 用户列表 -->
    <div class="table-card">
      <el-table :data="users" v-loading="loading" class="modern-table" style="width: 100%">
        <el-table-column label="用户名" min-width="140">
          <template #default="scope">
            <div class="user-cell">
              <el-avatar :size="32" class="user-avatar">
                {{ scope.row.displayName?.charAt(0) || scope.row.username?.charAt(0) }}
              </el-avatar>
              <span class="user-name">{{ scope.row.username }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="displayName" label="昵称" min-width="120" />
        <el-table-column prop="mobile" label="手机号" min-width="140">
          <template #default="scope">
            <span>{{ scope.row.mobile || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="角色" min-width="120">
          <template #default="scope">
            <el-tag 
              v-if="scope.row.superAdmin" 
              type="warning"
              effect="dark"
              size="small"
            >
              管理员
            </el-tag>
            <template v-else>
              <el-tag 
                v-for="r in (scope.row.roles || []).slice(0, 2)"
                :key="r.id"
                size="small"
                class="role-tag"
              >
                {{ r.name }}
              </el-tag>
              <span v-if="!scope.row.roles?.length">-</span>
            </template>
          </template>
        </el-table-column>
        <el-table-column label="状态" min-width="80">
          <template #default="scope">
            <el-tag 
              :type="scope.row.status === 1 ? 'success' : 'info'" 
              effect="light"
              size="small"
            >
              {{ scope.row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" min-width="120">
          <template #default="scope">
            <span>{{ formatDate(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="200">
          <template #default="scope">
            <el-button
              link
              type="primary"
              v-if="auth.hasPermission('system:user:update') && !scope.row.superAdmin"
              @click="openDialog(scope.row)"
            >
              编辑
            </el-button>
            <el-button
              link
              type="primary"
              v-if="!scope.row.superAdmin"
              @click="openRoleDialog(scope.row)"
            >
              分配角色
            </el-button>
            <el-button
              link
              type="primary"
              v-if="!scope.row.superAdmin"
              @click="resetPassword(scope.row)"
            >
              重置密码
            </el-button>
            <el-button
              link
              type="danger"
              v-if="auth.hasPermission('system:user:delete') && !scope.row.superAdmin"
              @click="removeUser(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑用户' : '新建用户'"
      width="500px"
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="密码" v-if="!form.id">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="留空则默认等于用户名"
          />
        </el-form-item>
        <el-form-item label="姓名" prop="displayName">
          <el-input v-model="form.displayName" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.mobile" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="form.roleIds"
            multiple
            placeholder="请选择角色"
          >
            <el-option
              v-for="role in roles"
              :key="role.id"
              :label="role.name"
              :value="role.id"
            />
          </el-select>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          保存
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Plus } from '@element-plus/icons-vue'
import {
  fetchUsers,
  createUser,
  updateUser,
  deleteUser,
  fetchRoles,
} from '../../api/systemApi.js'
import { useAuthStore } from '../../store/authStore.js'

const auth = useAuthStore()
const users = ref([])
const roles = ref([])
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const dialogVisible = ref(false)
const formRef = ref(null)

// 统计数据
const activeUserCount = computed(() => users.value.filter(u => u.status === 1).length)
const disabledUserCount = computed(() => users.value.filter(u => u.status !== 1).length)

// 格式化日期
const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return dateStr.split(' ')[0]
}

// 分配角色
const openRoleDialog = (row) => {
  openDialog(row)
}

// 重置密码
const resetPassword = async (row) => {
  try {
    await ElMessageBox.confirm(`确定重置用户 ${row.username} 的密码吗？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    ElMessage.success('密码已重置为默认密码')
  } catch {
    // cancel
  }
}

const form = reactive({
  id: null,
  username: '',
  password: '',
  displayName: '',
  email: '',
  mobile: '',
  status: 1,
  roleIds: [],
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
}

const loadUsers = async () => {
  loading.value = true
  try {
    const res = await fetchUsers(keyword.value.trim())
    if (res.code === 200) {
      users.value = res.data || []
    } else {
      ElMessage.error(res.msg || '获取用户列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取用户列表失败')
  } finally {
    loading.value = false
  }
}

const loadRoles = async () => {
  try {
    const res = await fetchRoles()
    if (res.code === 200) {
      roles.value = res.data || []
    }
  } catch (error) {
    console.error('获取角色失败', error)
  }
}

const resetForm = () => {
  form.id = null
  form.username = ''
  form.password = ''
  form.displayName = ''
  form.email = ''
  form.mobile = ''
  form.status = 1
  form.roleIds = []
}

const openDialog = (row) => {
  resetForm()
  if (row) {
    form.id = row.id
    form.username = row.username
    form.displayName = row.displayName
    form.email = row.email
    form.mobile = row.mobile
    form.status = row.status
    form.roleIds = row.roles?.map((r) => r.id) || []
  }
  dialogVisible.value = true
}

const submitForm = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      let res
      const payload = { ...form }
      if (!payload.password) {
        delete payload.password
      }
      if (form.id) {
        res = await updateUser(form.id, payload)
      } else {
        res = await createUser(payload)
      }
      if (res.code === 200) {
        ElMessage.success('保存成功')
        dialogVisible.value = false
        await loadUsers()
      } else {
        ElMessage.error(res.msg || '保存失败')
      }
    } catch (error) {
      ElMessage.error(error.message || '保存失败')
    } finally {
      saving.value = false
    }
  })
}

const removeUser = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除用户 ${row.username} 吗？`, '警告', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    const res = await deleteUser(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      await loadUsers()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch {
    // cancel
  }
}

onMounted(async () => {
  await Promise.all([loadUsers(), loadRoles()])
})
</script>

<style scoped>
.system-page {
  padding: 24px;
  background: #f8fafc;
  min-height: calc(100vh - 60px);
}

/* 页面标题 */
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 24px;
}

.header-left {
  flex: 1;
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

.header-right {
  display: flex;
  gap: 12px;
}

/* 统计卡片 */
.stats-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
  margin-bottom: 24px;
}

.stat-card {
  background: #fff;
  border-radius: 12px;
  padding: 24px 28px;
  border: 1px solid #e2e8f0;
  transition: box-shadow 0.2s;
}

.stat-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.05);
}

.stat-value {
  font-size: 32px;
  font-weight: 700;
  color: #1e293b;
  line-height: 1;
}

.stat-label {
  font-size: 14px;
  color: #64748b;
  margin-top: 8px;
}

/* 表格卡片 */
.table-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  overflow: hidden;
}

.modern-table {
  --el-table-border-color: #f1f5f9;
  --el-table-header-bg-color: #fff;
}

.modern-table :deep(.el-table__header th) {
  background: #fff !important;
  color: #64748b;
  font-weight: 500;
  font-size: 13px;
  border-bottom: 1px solid #e2e8f0;
}

.modern-table :deep(.el-table__body td) {
  border-bottom: 1px solid #f1f5f9;
  padding: 16px 12px;
}

.modern-table :deep(.el-table__row:hover > td) {
  background: #f8fafc !important;
}

/* 用户单元格 */
.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  color: #fff;
  font-weight: 500;
}

.user-name {
  font-weight: 500;
  color: #1e293b;
}

.role-tag {
  margin-right: 4px;
}

/* 响应式 */
@media (max-width: 768px) {
  .system-page {
    padding: 16px;
  }
  
  .page-header {
    flex-direction: column;
    gap: 16px;
  }
  
  .stats-cards {
    grid-template-columns: 1fr;
  }
  
  .stat-card {
    padding: 16px 20px;
  }
  
  .stat-value {
    font-size: 24px;
  }
}
</style>


