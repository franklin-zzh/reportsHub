<template>
  <div class="system-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">权限管理</h1>
        <p class="page-desc">管理系统权限，配置菜单和按钮权限</p>
      </div>
      <div class="header-right">
        <el-button
          type="primary"
          v-if="auth.hasPermission('system:permission:create')"
          @click="openDialog()"
        >
          <el-icon><Plus /></el-icon>新增权限
        </el-button>
        <el-button @click="loadPermissions" :loading="loading">
          刷新
        </el-button>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-cards">
      <div class="stat-card">
        <div class="stat-value">{{ permissions.length }}</div>
        <div class="stat-label">权限总数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ menuCount }}</div>
        <div class="stat-label">菜单权限</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ buttonCount }}</div>
        <div class="stat-label">按钮权限</div>
      </div>
    </div>

    <!-- 权限列表 -->
    <div class="table-card">
      <el-table :data="permissions" v-loading="loading" class="modern-table">
        <el-table-column prop="name" label="名称" width="180" />
        <el-table-column prop="code" label="编码" width="200" />
        <el-table-column prop="type" label="类型" width="100" />
        <el-table-column prop="routePath" label="路由" />
        <el-table-column prop="component" label="组件" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.status === 1 ? 'success' : 'info'">
              {{ scope.row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button
              size="small"
              v-if="auth.hasPermission('system:permission:update')"
              @click="openDialog(scope.row)"
            >
              编辑
            </el-button>
            <el-button
              size="small"
              type="danger"
              v-if="auth.hasPermission('system:permission:delete')"
              @click="removePermission(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑权限' : '新建权限'"
      width="520px"
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="编码" prop="code">
          <el-input v-model="form.code" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type">
            <el-option label="菜单" value="MENU" />
            <el-option label="按钮" value="BUTTON" />
            <el-option label="API" value="API" />
          </el-select>
        </el-form-item>
        <el-form-item label="父级菜单">
          <el-tree-select
            v-model="form.parentId"
            :data="permissionTree"
            :props="treeProps"
            check-strictly
            clearable
            placeholder="选择父级（可选）"
          />
        </el-form-item>
        <el-form-item label="路由路径">
          <el-input v-model="form.routePath" placeholder="/system/users" />
        </el-form-item>
        <el-form-item label="组件路径">
          <el-input v-model="form.component" placeholder="system/UserManagementPage" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" placeholder="Element图标名，可选" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item label="隐藏">
          <el-switch v-model="form.hidden" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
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
  fetchPermissions,
  fetchPermissionTree,
  createPermission,
  updatePermission,
  deletePermission,
} from '../../api/systemApi.js'
import { useAuthStore } from '../../store/authStore.js'

const auth = useAuthStore()
const permissions = ref([])
const permissionTree = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const formRef = ref(null)
const treeProps = { label: 'name', value: 'id', children: 'children' }

// 统计数据
const menuCount = computed(() => permissions.value.filter(p => p.type === 'MENU').length)
const buttonCount = computed(() => permissions.value.filter(p => p.type === 'BUTTON').length)

const form = reactive({
  id: null,
  parentId: null,
  name: '',
  code: '',
  type: 'MENU',
  routePath: '',
  component: '',
  icon: '',
  method: '',
  sort: 0,
  hidden: false,
  status: 1,
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入编码', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
}

const loadPermissions = async () => {
  loading.value = true
  try {
    const [listRes, treeRes] = await Promise.all([
      fetchPermissions(),
      fetchPermissionTree(),
    ])
    if (listRes.code === 200) {
      permissions.value = listRes.data || []
    } else {
      ElMessage.error(listRes.msg || '获取权限列表失败')
    }
    if (treeRes.code === 200) {
      permissionTree.value = treeRes.data || []
    }
  } catch (error) {
    ElMessage.error(error.message || '获取权限数据失败')
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  form.id = null
  form.parentId = null
  form.name = ''
  form.code = ''
  form.type = 'MENU'
  form.routePath = ''
  form.component = ''
  form.icon = ''
  form.method = ''
  form.sort = 0
  form.hidden = false
  form.status = 1
}

const openDialog = (row) => {
  resetForm()
  if (row) {
    Object.assign(form, row)
  }
  dialogVisible.value = true
}

const submitForm = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      let res
      if (form.id) {
        res = await updatePermission(form.id, form)
      } else {
        res = await createPermission(form)
      }
      if (res.code === 200) {
        ElMessage.success('保存成功')
        dialogVisible.value = false
        await loadPermissions()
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

const removePermission = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除权限 ${row.name} 吗？`, '警告', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    const res = await deletePermission(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      await loadPermissions()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch {
    // cancel
  }
}

onMounted(() => {
  loadPermissions()
})
</script>

<style scoped>
.system-page {
  padding: 24px;
  background: #f8fafc;
  min-height: calc(100vh - 60px);
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 24px;
}

.header-left { flex: 1; }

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
}

.stat-value {
  font-size: 32px;
  font-weight: 700;
  color: #1e293b;
}

.stat-label {
  font-size: 14px;
  color: #64748b;
  margin-top: 8px;
}

.table-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  overflow: hidden;
}

.modern-table {
  --el-table-border-color: #f1f5f9;
}

.modern-table :deep(.el-table__header th) {
  background: #fff !important;
  color: #64748b;
  font-weight: 500;
  font-size: 13px;
}

.modern-table :deep(.el-table__row:hover > td) {
  background: #f8fafc !important;
}

@media (max-width: 768px) {
  .system-page { padding: 16px; }
  .page-header { flex-direction: column; gap: 16px; }
  .stats-cards { grid-template-columns: 1fr; }
}
</style>


