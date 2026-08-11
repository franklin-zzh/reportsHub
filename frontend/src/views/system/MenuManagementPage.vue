<template>
  <div class="system-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">菜单管理</h1>
        <p class="page-desc">查看系统菜单结构和权限配置</p>
      </div>
      <div class="header-right">
        <el-button @click="loadTree" :loading="loading">
          刷新
        </el-button>
      </div>
    </div>

    <!-- 菜单树 -->
    <div class="tree-card">
      <el-tree
        :data="treeData"
        :props="treeProps"
        node-key="id"
        default-expand-all
        v-loading="loading"
      >
        <template #default="{ data }">
          <span class="node-label">
            <strong>{{ data.name }}</strong>
            <em>({{ data.code }})</em>
            <el-tag size="small" class="node-tag" :type="getTypeColor(data.type)">{{ data.type }}</el-tag>
            <span v-if="data.routePath" class="node-desc">{{ data.routePath }}</span>
          </span>
        </template>
      </el-tree>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { fetchPermissionTree } from '../../api/systemApi.js'

const loading = ref(false)
const treeData = ref([])
const treeProps = { label: 'name', children: 'children' }

const getTypeColor = (type) => {
  const colors = { MENU: 'primary', BUTTON: 'success', API: 'warning' }
  return colors[type] || 'info'
}

const loadTree = async () => {
  loading.value = true
  try {
    const res = await fetchPermissionTree()
    if (res.code === 200) {
      treeData.value = res.data || []
    } else {
      ElMessage.error(res.msg || '获取菜单树失败')
    }
  } catch (error) {
    ElMessage.error(error.message || '获取菜单树失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadTree()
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

.tree-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  padding: 20px;
}

.tree-card :deep(.el-tree-node__content) {
  height: 40px;
}

.tree-card :deep(.el-tree-node__content:hover) {
  background: #f8fafc;
}

.node-label {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}

.node-label strong {
  color: #1e293b;
}

.node-label em {
  color: #94a3b8;
  font-style: normal;
  font-size: 12px;
}

.node-tag {
  text-transform: uppercase;
  font-size: 11px;
}

.node-desc {
  color: #64748b;
  font-size: 12px;
}

@media (max-width: 768px) {
  .system-page { padding: 16px; }
  .page-header { flex-direction: column; gap: 16px; }
}
</style>


