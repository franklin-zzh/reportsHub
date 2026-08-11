<template>
  <div class="medreport-page">
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">报告管理</h1>
        <p class="page-desc">第三方医院报告的上传、更新、删除与查询（RustFS 存储）</p>
      </div>
      <div class="header-right">
        <el-button
          v-if="auth.hasPermission('medreport:upload')"
          type="primary"
          @click="openUploadDialog"
        >
          <el-icon><Upload /></el-icon>上传报告
        </el-button>
        <el-button :loading="loading" @click="loadReports">刷新</el-button>
      </div>
    </div>

    <el-tabs v-model="activeTab">
      <!-- ==================== 报告管理 ==================== -->
      <el-tab-pane label="报告管理" name="reports">
        <!-- 查询条件 -->
        <div class="filter-bar">
          <el-select
            v-model="query.hospitalId"
            placeholder="请选择医院"
            clearable
            style="width: 220px"
            @change="loadReports"
          >
            <el-option
              v-for="h in hospitals"
              :key="h.hospitalId"
              :label="`${h.hospitalName}（${h.hospitalId}）`"
              :value="h.hospitalId"
            />
          </el-select>
          <el-input
            v-model="query.serviceBillId"
            placeholder="服务单号 serviceBillId"
            clearable
            style="width: 220px"
            @keyup.enter="loadReports"
          />
          <el-date-picker
            v-model="timeRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 380px"
          />
          <el-button type="primary" @click="loadReports">
            <el-icon><Search /></el-icon>查询
          </el-button>
          <el-button @click="resetQuery">重置</el-button>
        </div>

        <!-- 报告列表 -->
        <div class="table-card">
          <el-table :data="reportRows" v-loading="loading" style="width: 100%">
            <el-table-column prop="serviceBillId" label="服务单号" min-width="160" show-overflow-tooltip />
            <el-table-column prop="fileName" label="文件名" min-width="180" show-overflow-tooltip />
            <el-table-column label="文件大小" width="110">
              <template #default="scope">{{ formatSize(scope.row.fileSize) }}</template>
            </el-table-column>
            <el-table-column label="报告时间" width="170">
              <template #default="scope">{{ formatTime(scope.row.reportTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="scope">
                <el-button link type="primary" @click="downloadReport(scope.row)">
                  <el-icon><Download /></el-icon>下载
                </el-button>
                <el-button
                  v-if="auth.hasPermission('medreport:update')"
                  link
                  type="warning"
                  @click="openUpdateDialog(scope.row)"
                >
                  <el-icon><Edit /></el-icon>更新
                </el-button>
                <el-button
                  v-if="auth.hasPermission('medreport:delete')"
                  link
                  type="danger"
                  @click="handleDelete(scope.row)"
                >
                  <el-icon><Delete /></el-icon>删除
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无报告数据" />
            </template>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="query.page"
              v-model:page-size="query.size"
              :total="total"
              :page-sizes="[10, 20, 50]"
              layout="total, sizes, prev, pager, next, jumper"
              @current-change="loadReports"
              @size-change="loadReports"
            />
          </div>
        </div>
      </el-tab-pane>

      <!-- ==================== 医院管理 ==================== -->
      <el-tab-pane v-if="auth.hasPermission('medreport:hospital:manage')" label="医院管理" name="hospitals">
        <div class="filter-bar">
          <el-button type="primary" @click="openHospitalDialog()">
            <el-icon><Plus /></el-icon>新增医院
          </el-button>
          <el-button :loading="loadingHospitals" @click="loadHospitals">刷新</el-button>
        </div>
        <div class="table-card">
          <el-table :data="hospitals" v-loading="loadingHospitals" style="width: 100%">
            <el-table-column prop="hospitalId" label="医院编号" width="120" />
            <el-table-column prop="hospitalName" label="医院名称" min-width="160" show-overflow-tooltip />
            <el-table-column label="Access Key" min-width="200">
              <template #default="scope">
                <span class="secret-text">{{ scope.row.accessKey }}</span>
                <el-button link type="primary" @click="copyText(scope.row.accessKey)">复制</el-button>
              </template>
            </el-table-column>
            <el-table-column label="Access Secret" min-width="200">
              <template #default="scope">
                <span class="secret-text">{{ maskSecret(scope.row.accessSecret) }}</span>
                <el-button link type="primary" @click="copyText(scope.row.accessSecret)">复制</el-button>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="scope">
                <el-tag :type="scope.row.status === 1 ? 'success' : 'info'" size="small">
                  {{ scope.row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="scope">
                <el-button link type="primary" @click="openHospitalDialog(scope.row)">编辑</el-button>
                <el-button link type="danger" @click="handleDeleteHospital(scope.row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 上传报告对话框 -->
    <el-dialog v-model="uploadVisible" title="上传报告" width="480px" :close-on-click-modal="false">
      <el-form :model="uploadForm" label-width="110px">
        <el-form-item label="医院" required>
          <el-select v-model="uploadForm.hospitalId" placeholder="请选择医院" style="width: 100%">
            <el-option
              v-for="h in hospitals"
              :key="h.hospitalId"
              :label="`${h.hospitalName}（${h.hospitalId}）`"
              :value="h.hospitalId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="服务单号" required>
          <el-input v-model="uploadForm.serviceBillId" placeholder="第三方服务单号/条码号" />
        </el-form-item>
        <el-form-item label="报告文件" required>
          <input ref="uploadInputRef" type="file" accept=".pdf,application/pdf" @change="onUploadFileChange" />
          <div v-if="uploadForm.file" class="file-hint">已选择：{{ uploadForm.file.name }}</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitUpload">上传</el-button>
      </template>
    </el-dialog>

    <!-- 更新报告对话框 -->
    <el-dialog v-model="updateVisible" title="更新报告" width="480px" :close-on-click-modal="false">
      <el-form label-width="110px">
        <el-form-item label="服务单号">
          <el-input :model-value="updateForm.serviceBillId" disabled />
        </el-form-item>
        <el-form-item label="原文件名">
          <el-input :model-value="updateForm.fileName" disabled />
        </el-form-item>
        <el-form-item label="新文件" required>
          <input ref="updateInputRef" type="file" accept=".pdf,application/pdf" @change="onUpdateFileChange" />
          <div v-if="updateForm.file" class="file-hint">已选择：{{ updateForm.file.name }}</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="updateVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitUpdate">替换</el-button>
      </template>
    </el-dialog>

    <!-- 医院新增/编辑对话框 -->
    <el-dialog v-model="hospitalDialogVisible" :title="hospitalForm.id ? '编辑医院' : '新增医院'" width="520px" :close-on-click-modal="false">
      <el-form :model="hospitalForm" label-width="110px">
        <el-form-item label="医院编号" required>
          <el-input v-model="hospitalForm.hospitalId" :disabled="!!hospitalForm.id" placeholder="如 H001，保存后不可修改" />
        </el-form-item>
        <el-form-item label="医院名称" required>
          <el-input v-model="hospitalForm.hospitalName" placeholder="医院名称" />
        </el-form-item>
        <el-form-item label="Access Key">
          <el-input v-model="hospitalForm.accessKey" placeholder="留空则自动生成" />
        </el-form-item>
        <el-form-item label="Access Secret">
          <el-input v-model="hospitalForm.accessSecret" placeholder="留空则自动生成" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="hospitalForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="hospitalForm.remark" type="textarea" :rows="2" placeholder="备注信息" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="hospitalDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitHospital">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Upload, Search, Download, Edit, Delete } from '@element-plus/icons-vue'
import { useAuthStore } from '../../store/authStore.js'
import {
  fetchReports,
  uploadReport,
  updateReport,
  deleteReport,
  fetchHospitals,
  createHospital,
  updateHospital,
  deleteHospital,
} from '../../api/medReportApi.js'

const auth = useAuthStore()

const activeTab = ref('reports')
const loading = ref(false)
const submitting = ref(false)
const loadingHospitals = ref(false)

// ---------- 报告列表 ----------
const hospitals = ref([])
const reportRows = ref([])
const total = ref(0)
const timeRange = ref(null)
const query = reactive({
  hospitalId: '',
  serviceBillId: '',
  startTime: '',
  endTime: '',
  page: 1,
  size: 20,
})

async function loadHospitals() {
  loadingHospitals.value = true
  try {
    const res = await fetchHospitals()
    hospitals.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载医院列表失败：' + (e.response?.data?.msg || e.message))
  } finally {
    loadingHospitals.value = false
  }
}

async function loadReports() {
  if (!query.hospitalId) {
    reportRows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const params = { ...query }
    params.startTime = timeRange.value?.[0] || ''
    params.endTime = timeRange.value?.[1] || ''
    const res = await fetchReports(params)
    const page = (res && res.data) || { records: [], total: 0 }
    reportRows.value = page.records || []
    total.value = page.total || 0
  } catch (e) {
    ElMessage.error('查询报告失败：' + (e.response?.data?.msg || e.message))
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.hospitalId = ''
  query.serviceBillId = ''
  timeRange.value = null
  query.page = 1
  loadReports()
}

// ---------- 上传 ----------
const uploadVisible = ref(false)
const uploadInputRef = ref(null)
const uploadForm = reactive({ hospitalId: '', serviceBillId: '', file: null })

function openUploadDialog() {
  uploadForm.hospitalId = query.hospitalId || ''
  uploadForm.serviceBillId = ''
  uploadForm.file = null
  uploadVisible.value = true
  nextTick(() => { if (uploadInputRef.value) uploadInputRef.value.value = '' })
}

function onUploadFileChange(e) {
  uploadForm.file = e.target.files?.[0] || null
}

async function submitUpload() {
  if (!uploadForm.hospitalId) return ElMessage.warning('请选择医院')
  if (!uploadForm.serviceBillId) return ElMessage.warning('请输入服务单号')
  if (!uploadForm.file) return ElMessage.warning('请选择报告文件')
  submitting.value = true
  try {
    await uploadReport(uploadForm.hospitalId, uploadForm.serviceBillId.trim(), uploadForm.file)
    ElMessage.success('上传成功')
    uploadVisible.value = false
    query.hospitalId = uploadForm.hospitalId
    query.page = 1
    await loadReports()
  } catch (e) {
    ElMessage.error('上传失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

// ---------- 更新 ----------
const updateVisible = ref(false)
const updateInputRef = ref(null)
const updateForm = reactive({ id: null, serviceBillId: '', fileName: '', file: null })

function openUpdateDialog(row) {
  updateForm.id = row.id
  updateForm.serviceBillId = row.serviceBillId
  updateForm.fileName = row.fileName
  updateForm.file = null
  updateVisible.value = true
  nextTick(() => { if (updateInputRef.value) updateInputRef.value.value = '' })
}

function onUpdateFileChange(e) {
  updateForm.file = e.target.files?.[0] || null
}

async function submitUpdate() {
  if (!updateForm.file) return ElMessage.warning('请选择新的报告文件')
  submitting.value = true
  try {
    await updateReport(updateForm.id, updateForm.file)
    ElMessage.success('更新成功')
    updateVisible.value = false
    await loadReports()
  } catch (e) {
    ElMessage.error('更新失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

// ---------- 删除 ----------
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除报告「${row.fileName}」吗？删除后无法恢复。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteReport(row.id)
    ElMessage.success('删除成功')
    await loadReports()
  } catch (e) {
    ElMessage.error('删除失败：' + (e.response?.data?.msg || e.message))
  }
}

// ---------- 下载 ----------
function downloadReport(row) {
  if (row.downloadUrl) {
    window.open(row.downloadUrl, '_blank')
  } else {
    ElMessage.warning('该报告暂无可用的下载链接')
  }
}

// ---------- 医院管理 ----------
const hospitalDialogVisible = ref(false)
const hospitalForm = reactive({ id: null, hospitalId: '', hospitalName: '', accessKey: '', accessSecret: '', status: 1, remark: '' })

function openHospitalDialog(row) {
  hospitalForm.id = row?.id || null
  hospitalForm.hospitalId = row?.hospitalId || ''
  hospitalForm.hospitalName = row?.hospitalName || ''
  hospitalForm.accessKey = row?.accessKey || ''
  hospitalForm.accessSecret = row?.accessSecret || ''
  hospitalForm.status = row?.status ?? 1
  hospitalForm.remark = row?.remark || ''
  hospitalDialogVisible.value = true
}

async function submitHospital() {
  if (!hospitalForm.hospitalId.trim()) return ElMessage.warning('请输入医院编号')
  if (!hospitalForm.hospitalName.trim()) return ElMessage.warning('请输入医院名称')
  submitting.value = true
  try {
    if (hospitalForm.id) {
      await updateHospital({ ...hospitalForm })
      ElMessage.success('更新成功')
    } else {
      const res = await createHospital({ ...hospitalForm })
      ElMessage.success('新增成功，Access Key: ' + (res?.data?.accessKey || ''))
    }
    hospitalDialogVisible.value = false
    await loadHospitals()
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

async function handleDeleteHospital(row) {
  try {
    await ElMessageBox.confirm(`确定删除医院「${row.hospitalName}」吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteHospital(row.id)
    ElMessage.success('删除成功')
    await loadHospitals()
  } catch (e) {
    ElMessage.error('删除失败：' + (e.response?.data?.msg || e.message))
  }
}

// ---------- 工具 ----------
function formatSize(bytes) {
  if (!bytes && bytes !== 0) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

function formatTime(t) {
  return t ? String(t).replace('T', ' ') : '-'
}

function maskSecret(s) {
  if (!s) return '-'
  if (s.length <= 8) return '****'
  return s.slice(0, 4) + '****' + s.slice(-4)
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text || '')
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动复制')
  }
}

onMounted(async () => {
  await loadHospitals()
  await loadReports()
})
</script>

<style scoped>
.medreport-page {
  padding: 20px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.page-title {
  font-size: 20px;
  font-weight: 600;
  margin: 0;
  color: var(--el-text-color-primary);
}

.page-desc {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.filter-bar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  margin-bottom: 16px;
}

.table-card {
  background: var(--el-bg-color);
  border-radius: 8px;
  padding: 8px 16px 16px;
  border: 1px solid var(--el-border-color-lighter);
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.secret-text {
  font-family: 'Courier New', monospace;
  margin-right: 6px;
  word-break: break-all;
}

.file-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-color-primary);
}
</style>
