<template>
  <div class="system-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">角色管理</h1>
        <p class="page-desc">管理系统角色，配置角色权限</p>
      </div>
      <div class="header-right">
        <el-button
          type="primary"
          v-if="auth.hasPermission('system:role:create')"
          @click="openDialog()"
        >
          <el-icon><Plus /></el-icon>新增角色
        </el-button>
        <el-button @click="loadRoles" :loading="loading">
          刷新
        </el-button>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-cards">
      <div class="stat-card">
        <div class="stat-value">{{ roles.length }}</div>
        <div class="stat-label">角色总数</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ activeRoleCount }}</div>
        <div class="stat-label">启用角色</div>
      </div>
      <div class="stat-card">
        <div class="stat-value">{{ builtInRoleCount }}</div>
        <div class="stat-label">内置角色</div>
      </div>
    </div>

    <!-- 角色列表 -->
    <div class="table-card">
      <el-table :data="roles" v-loading="loading" class="modern-table">
        <el-table-column prop="code" label="角色编码" width="160" />
        <el-table-column prop="name" label="角色名称" width="160" />
        <el-table-column prop="description" label="描述" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.status === 1 ? 'success' : 'info'">
              {{ scope.row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="权限" min-width="200">
          <template #default="scope">
            <el-tag
              v-for="perm in scope.row.permissions || []"
              :key="perm.id"
              size="small"
              class="perm-tag"
            >
              {{ perm.name }} ({{ perm.code }})
            </el-tag>
            <span v-if="!scope.row.permissions || scope.row.permissions.length === 0">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button
              size="small"
              v-if="auth.hasPermission('system:role:update') && !scope.row.builtIn"
              @click="openDialog(scope.row)"
            >
              编辑
            </el-button>
            <span
              v-else
              class="built-in-tip"
            >
              内置角色不可编辑
            </span>
            <el-button
              size="small"
              type="danger"
              v-if="auth.hasPermission('system:role:delete') && !scope.row.builtIn"
              @click="removeRole(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑角色' : '新建角色'"
      width="820px"
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input type="textarea" v-model="form.description" rows="2" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="权限">
          <div style="height:420px; overflow:auto; padding:12px; border:1px solid #ebeef5; border-radius:4px; width:100%;">
            <template v-if="permissionTree && permissionTree.length > 0">
              <el-tree
                ref="permTreeRef"
                :data="permissionTree"
                node-key="id"
                show-checkbox
                :props="treeProps"
                :default-checked-keys="form.permissionIds"
                :check-strictly="true"
                style="width:100%;"
              />
            </template>
            <template v-else>
              <div style="padding:24px; text-align:center; color:#9aa0ac">
                暂无权限数据
                <div style="margin-top:8px">
                  <el-button size="mini" @click="loadPermissionTree">重试加载权限</el-button>
                </div>
              </div>
            </template>
          </div>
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
  fetchRoles,
  createRole,
  updateRole,
  deleteRole,
  fetchPermissions,
  fetchPermissionTree,
} from '../../api/systemApi.js'
import { useAuthStore } from '../../store/authStore.js'

const auth = useAuthStore()
const roles = ref([])
const permissions = ref([])
const permissionTree = ref([])
const permTreeRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const formRef = ref(null)

// 统计数据
const activeRoleCount = computed(() => roles.value.filter(r => r.status === 1).length)
const builtInRoleCount = computed(() => roles.value.filter(r => r.builtIn).length)

const form = reactive({
  id: null,
  code: '',
  name: '',
  description: '',
  status: 1,
  permissionIds: [],
})

const rules = {
  code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}

const flatPermissions = computed(() => permissions.value || [])
const treeProps = { label: 'name', children: 'children', expandOnClickNode: false }

const loadPermissions = async () => {
  try {
    const res = await fetchPermissions()
    if (res.code === 200) {
      permissions.value = res.data || []
    }
  } catch (error) {
    console.error('获取权限列表失败', error)
  }
}

const loadPermissionTree = async () => {
  try {
    const res = await fetchPermissionTree()
    if (res.code === 200) {
      permissionTree.value = res.data || []
    }
  } catch (error) {
    console.error('获取权限树失败', error)
  }
}

const loadRoles = async () => {
  loading.value = true
  try {
    const res = await fetchRoles()
    if (res.code === 200) {
      roles.value = res.data || []
    } else {
      ElMessage.error(res.msg || '获取角色列表失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取角色列表失败')
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  form.id = null
  form.code = ''
  form.name = ''
  form.description = ''
  form.status = 1
  form.permissionIds = []
}

const openDialog = (row) => {
  resetForm()
  if (row) {
    form.id = row.id
    form.code = row.code
    form.name = row.name
    form.description = row.description
    form.status = row.status
    form.permissionIds = row.permissions?.map((p) => p.id) || []
  }
  dialogVisible.value = true
  // set checked keys after dialog shows
  setTimeout(() => {
    if (permTreeRef.value && Array.isArray(form.permissionIds)) {
      try {
        permTreeRef.value.setCheckedKeys(form.permissionIds)
      } catch (e) {
        // ignore if tree not ready
      }
    }
  }, 0)
}

const submitForm = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      let res
      // collect checked permission ids from tree if available
      if (permTreeRef.value) {
        try {
          form.permissionIds = permTreeRef.value.getCheckedKeys()
        } catch (e) {
          // fallback: keep existing
        }
      }
      if (form.id) {
        res = await updateRole(form.id, form)
      } else {
        res = await createRole(form)
      }
      if (res.code === 200) {
        ElMessage.success('保存成功')
        dialogVisible.value = false
        await loadRoles()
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

const removeRole = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除角色 ${row.name} 吗？`, '警告', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    const res = await deleteRole(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      await loadRoles()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch {
    // cancel
  }
}

onMounted(async () => {
  await Promise.all([loadRoles(), loadPermissions(), loadPermissionTree()])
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

.perm-tag {
  margin: 2px;
}

.built-in-tip {
  color: #a0aec0;
  font-size: 12px;
  margin-left: 8px;
}

@media (max-width: 768px) {
  .system-page { padding: 16px; }
  .page-header { flex-direction: column; gap: 16px; }
  .stats-cards { grid-template-columns: 1fr; }
}
</style>


