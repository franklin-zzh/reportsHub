<template>
  <el-dialog 
    :model-value="visible" 
    @update:model-value="$emit('update:visible', $event)" 
    width="70%" 
    :before-close="handleClose"
    :close-on-click-modal="false"
    top="6vh"
    append-to-body
    class="report-dialog"
  >
    <template #header>
      <div class="dialog-header">
        <div class="header-title">
          <el-icon><Upload /></el-icon>
          <span>提交实验结果</span>
        </div>
        <div class="header-subtitle">
          服务单 ID：{{ serviceBillId || '-' }} ｜ 样本数量：{{ sampleCodeList?.length || 0 }}
        </div>
      </div>
    </template>
    <div class="report-submission-form">
      <!-- 订单基本信息 -->
      <el-card class="order-info-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>订单基本信息</span>
          </div>
        </template>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="服务单ID">{{ serviceBillId }}</el-descriptions-item>
          <el-descriptions-item label="产品编码">{{ goodsCode }}</el-descriptions-item>
          <el-descriptions-item label="样本数量">{{ sampleCodeList?.length || 0 }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <!-- 节点编码设置 -->
      <el-card class="node-code-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>节点编码设置</span>
          </div>
        </template>
        <el-form-item label="节点编码" required>
          <el-select 
            v-model="nodeCode" 
            placeholder="请选择节点编码" 
            :disabled="submitting"
            style="width: 400px;"
            filterable
            clearable
          >
            <el-option
              v-for="node in nodeNumberList"
              :key="node.id"
              :label="`${node.nodeNumber}${node.description ? ' - ' + node.description : ''}`"
              :value="node.nodeNumber"
            />
          </el-select>
        </el-form-item>
      </el-card>

      <!-- 样本实验结果 -->
      <el-card class="samples-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>样本实验结果</span>
          </div>
        </template>

        <el-table :data="sampleResults" border style="width: 100%">
          <el-table-column prop="sampleCode" label="样本编码" width="200" />
          <el-table-column label="样本信息" width="250">
            <template #default="scope">
              <div v-if="getSampleInfo(scope.row.sampleCode)">
                <div><strong>用途:</strong> 
                  <el-tag 
                    :type="getSampleInfo(scope.row.sampleCode).samplePurpose ? 'danger' : 'info'" 
                    size="small"
                  >
                    {{ getSampleInfo(scope.row.sampleCode).samplePurpose ? '实验' : '备用' }}
                  </el-tag>
                </div>
              </div>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="报告文件" min-width="300">
            <template #default="scope">
              <div class="file-upload-area">
                <el-upload
                  :auto-upload="false"
                  :show-file-list="false"
                  :on-change="(file, fileList) => handleFileSelect(file, scope.row)"
                  accept=".pdf,.doc,.docx,.xls,.xlsx,.png,.jpg,.jpeg"
                  :disabled="submitting"
                >
                  <el-button :disabled="submitting" type="primary" plain>
                    <el-icon><Upload /></el-icon>
                    {{ scope.row.selectedFile ? '重新选择文件' : '选择文件' }}
                  </el-button>
                </el-upload>
                <div v-if="scope.row.selectedFile" class="selected-file-info">
                  <el-icon class="file-icon"><Document /></el-icon>
                  <span class="file-name">{{ scope.row.selectedFile.name }}</span>
                  <el-button 
                    size="small" 
                    type="danger" 
                    link 
                    @click="removeFile(scope.row)"
                    :disabled="submitting"
                  >
                    移除
                  </el-button>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="140">
            <template #default="scope">
              <div v-if="getSampleInfo(scope.row.sampleCode)">
                <!-- 上传中状态（提交时显示） -->
                <div v-if="scope.row.uploading" class="upload-status">
                  <el-icon class="loading"><Loading /></el-icon>
                  <span class="ml-1">上传中...</span>
                </div>
                <!-- 实验样本必须选择文件 -->
                <el-tag 
                  v-else-if="getSampleInfo(scope.row.sampleCode).samplePurpose"
                  :type="scope.row.selectedFile ? 'success' : 'danger'"
                >
                  {{ scope.row.selectedFile ? '已选择' : '必须选择' }}
                </el-tag>
                <!-- 备用样本可选选择文件 -->
                <el-tag 
                  v-else
                  :type="scope.row.selectedFile ? 'success' : 'info'"
                >
                  {{ scope.row.selectedFile ? '已选择' : '可选选择' }}
                </el-tag>
              </div>
              <el-tag v-else type="warning">无样本信息</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="handleClose" :disabled="submitting">取 消</el-button>
        <el-button type="primary" @click="submitResult" :loading="submitting">
          {{ submitting ? '提交中...' : '提交实验结果' }}
        </el-button>
      </div>
    </template>

  </el-dialog>
</template>

<script setup>
import { ref, computed, watch, defineEmits, defineProps, onUnmounted, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Upload, Loading } from '@element-plus/icons-vue'
import { submitExperimentResult, submitExperimentResultWithFiles, getNodeNumberList } from '../api/orderApi.js'

// Props
const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  serviceBillId: {
    type: String,
    required: true
  },
  goodsCode: {
    type: String,
    required: true
  },
  sampleCodeList: {
    type: Array,
    default: () => []
  },
  sampleInfoList: {
    type: Array,
    default: () => []
  }
})

// Emits
const emit = defineEmits(['update:visible', 'submit-success'])

// 响应式数据
const nodeCode = ref('')
const needBase64Convert = ref(false)
const submitting = ref(false)
const nodeNumberList = ref([])
const loadingNodeNumbers = ref(false)

// 样本结果数据
const sampleResults = ref([])

// 初始化样本结果数据
const initializeSampleResults = () => {
  sampleResults.value = (props.sampleCodeList || []).map(sampleCode => ({
    sampleCode,
    selectedFile: null,
    uploading: false // 上传状态
  }))
}

// 监听 props 变化
watch(() => props.sampleCodeList, () => {
  initializeSampleResults()
}, { immediate: true })

// 获取节点编码列表
const fetchNodeNumberList = async () => {
  if (loadingNodeNumbers.value) return
  loadingNodeNumbers.value = true
  try {
    const response = await getNodeNumberList()
    if (response && response.code === 200 && response.data) {
      nodeNumberList.value = response.data
    } else {
      ElMessage.warning('获取节点编码列表失败，请刷新重试')
    }
  } catch (error) {
    console.error('获取节点编码列表失败:', error)
    ElMessage.error('获取节点编码列表失败: ' + error.message)
  } finally {
    loadingNodeNumbers.value = false
  }
}

// 获取样本信息
const getSampleInfo = (sampleCode) => {
  return props.sampleInfoList?.find(sample => sample.samplerCode === sampleCode)
}


// 处理文件选择 - 仅保存文件对象，延迟到提交时上传
const handleFileSelect = (file, sampleResult) => {
  // 只保存文件对象，不立即上传
  sampleResult.selectedFile = file.raw
  sampleResult.uploading = false
  
  ElMessage.success(`文件 ${file.name} 已选择，将在提交时上传`)
}

// 移除文件
const removeFile = (sampleResult) => {
  // 清理文件对象，释放内存
  if (sampleResult.selectedFile) {
    console.log(`清理文件对象: ${sampleResult.selectedFile.name}`)
  }
  sampleResult.selectedFile = null
  sampleResult.uploading = false
  ElMessage.success('文件已移除')
}


// 验证表单
const validateForm = () => {
  if (!nodeCode.value.trim()) {
    ElMessage.error('请输入节点编码')
    return false
  }

  // 检查实验样本是否都已选择报告文件
  const experimentSamplesWithoutReport = sampleResults.value.filter(result => {
    const sampleInfo = getSampleInfo(result.sampleCode)
    // 如果是实验样本（samplePurpose为truthy值）但没有选择文件
    return sampleInfo && sampleInfo.samplePurpose && !result.selectedFile
  })
  
  if (experimentSamplesWithoutReport.length > 0) {
    const sampleCodes = experimentSamplesWithoutReport.map(r => r.sampleCode).join(', ')
    ElMessage.error(`实验样本必须选择报告文件，缺少报告的样本: ${sampleCodes}`)
    return false
  }

  return true
}

// 提交实验结果
const submitResult = async () => {
  if (!validateForm()) {
    return
  }

  try {
    await ElMessageBox.confirm(
      `确定要提交 ${sampleResults.value.length} 个样本的实验结果吗？`,
      '确认提交',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
      }
    )
  } catch {
    return // 用户取消
  }

  submitting.value = true

  try {
    // 使用事务性提交，避免文件冗余
    ElMessage.info('正在提交实验结果，请稍候...')
    
    // 1. 构建实验结果数据（不包含文件URL，文件将在后端统一处理）
    const experimentResultDataList = sampleResults.value
      .map(result => {
        const sampleInfo = getSampleInfo(result.sampleCode)
        const isBackupSample = !sampleInfo?.samplePurpose // 备用样本
        const hasFile = result.selectedFile !== null
        
        return {
          sampleCode: result.sampleCode,
          reportAddress: '', // 文件URL将在后端上传后填充
          isBackupSample,
          hasFile
        }
      })
      .filter(item => {
        // 如果是备用样本且没有文件，则过滤掉（不传输）
        if (item.isBackupSample && !item.hasFile) {
          console.log(`过滤备用样本 ${item.sampleCode}：无文件`)
          return false
        }
        return true
      })
      .map(item => ({
        sampleCode: item.sampleCode,
        reportAddress: item.reportAddress
      }))

    // 如果没有需要提交的样本，提示用户
    if (experimentResultDataList.length === 0) {
      ElMessage.warning('没有需要提交的实验结果')
      return
    }

    // 2. 构建文件映射
    const sampleFiles = new Map()
    sampleResults.value.forEach(result => {
      if (result.selectedFile && experimentResultDataList.some(item => item.sampleCode === result.sampleCode)) {
        sampleFiles.set(result.sampleCode, result.selectedFile)
        result.uploading = true // 显示上传状态
      }
    })

    // 构建对应的样本编码列表
    const filteredSampleCodeList = experimentResultDataList.map(item => item.sampleCode)
    
    // 提示用户实际提交的样本数量
    const totalSamples = sampleResults.value.length
    const submittedSamples = experimentResultDataList.length
    if (totalSamples > submittedSamples) {
      const skippedCount = totalSamples - submittedSamples
      console.log(`共${totalSamples}个样本，提交${submittedSamples}个，跳过${skippedCount}个备用样本（无文件）`)
    }

    // 3. 调用事务性API提交实验结果（包含文件）
    const response = await submitExperimentResultWithFiles(
      props.serviceBillId,
      props.goodsCode,
      nodeCode.value,
      filteredSampleCodeList,
      experimentResultDataList,
      sampleFiles,
      needBase64Convert.value
    )

    // 检查响应 - 适配LIMS API的code:"0"成功响应（注意：code是字符串）
    if (response && response.code === "0") {
      ElMessage.success('实验结果提交成功！')
      // 提交成功后清理文件对象，释放内存
      clearSelectedFiles()
      console.log('事务性实验结果提交成功，已清理文件对象')
      emit('submit-success', response)
      emit('update:visible', false)
    } else {
      // 重置上传状态
      sampleResults.value.forEach(result => {
        result.uploading = false
      })
      throw new Error(response?.msg || response?.message || '提交失败')
    }

  } catch (error) {
    console.error('提交实验结果失败:', error)
    // 重置上传状态
    sampleResults.value.forEach(result => {
      result.uploading = false
    })
    ElMessage.error('提交失败: ' + error.message)
  } finally {
    submitting.value = false
  }
}

// 处理关闭
const handleClose = () => {
  if (submitting.value) {
    ElMessage.warning('正在提交中，请稍候...')
    return
  }
  
  // 关闭对话框时清理选中的文件，释放内存
  clearSelectedFiles()
  console.log('对话框关闭，已清理选中的文件对象')
  
  emit('update:visible', false)
}

// 清理文件对象，释放内存
const clearSelectedFiles = () => {
  sampleResults.value.forEach(result => {
    if (result.selectedFile) {
      // 清除文件对象引用，让垃圾回收器释放内存
      result.selectedFile = null
      result.uploading = false
    }
  })
}

// 重置表单
const resetForm = () => {
  nodeCode.value = ''
  needBase64Convert.value = false
  // 先清理文件，再初始化，避免内存泄漏
  clearSelectedFiles()
  initializeSampleResults()
}

// 监听弹窗显示状态，重置表单
watch(() => props.visible, (newVal) => {
  if (newVal) {
    resetForm()
    // 当对话框打开时，获取节点编码列表
    fetchNodeNumberList()
  } else {
    // 对话框隐藏时也清理文件，确保内存释放
    clearSelectedFiles()
  }
})

// 组件挂载时获取节点编码列表
onMounted(() => {
  fetchNodeNumberList()
})

// 组件销毁时清理文件对象，防止内存泄漏
onUnmounted(() => {
  clearSelectedFiles()
  console.log('组件销毁，已清理所有文件对象')
})
</script>

<style scoped>
.report-dialog :deep(.el-dialog__header) {
  border-bottom: none;
  padding: 20px 24px 8px;
}

.report-dialog :deep(.el-dialog__body) {
  background: #f5f6fb;
  border-radius: 0 0 18px 18px;
  max-height: calc(100vh - 200px);
  overflow: auto;
  padding: 0 24px 24px;
}

.dialog-header {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.header-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 20px;
  font-weight: 600;
  color: #1f2a37;
}

.header-subtitle {
  font-size: 13px;
  color: #6b7280;
}

.report-submission-form {
  padding: 16px 0;
}

.order-info-card,
.node-code-card,
.samples-card {
  margin-bottom: 16px;
  border-radius: 12px;
  border: none;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.08);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-header span {
  font-weight: 600;
  color: #1f2937;
}


.file-upload-area {
  width: 100%;
}

.selected-file-info {
  display: flex;
  align-items: center;
  margin-top: 8px;
  padding: 4px 8px;
  background-color: #f5f7fa;
  border-radius: 4px;
}

.upload-status {
  display: flex;
  align-items: center;
  color: #409eff;
  font-size: 14px;
}

.upload-status .loading {
  animation: rotate 2s linear infinite;
}

@keyframes rotate {
  from {
    transform: rotate(0deg);
  }
  to {
    transform: rotate(360deg);
  }
}

.file-icon {
  color: #409eff;
  margin-right: 8px;
}

.file-name {
  flex: 1;
  margin-right: 8px;
  font-size: 12px;
  color: #606266;
}

.dialog-footer {
  text-align: right;
}

.ml-2 {
  margin-left: 8px;
}

/* 表格样式调整 */
.el-table {
  font-size: 13px;
}

.el-table .el-table__cell {
  padding: 8px 0;
}

/* 上传组件样式 */
.el-upload {
  display: inline-block;
}

.el-upload .el-button {
  padding: 8px 15px;
}
</style>
