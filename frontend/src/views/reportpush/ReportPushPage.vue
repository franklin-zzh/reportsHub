<template>
  <div class="reportpush-page">
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">报告推送</h1>
        <p class="page-desc">读取本地订单 → 确认服务器报告文件 → 上传 RustFS → 推送给医院</p>
      </div>
      <div class="header-right">
        <el-button :loading="loading" @click="loadOrders">
          <el-icon><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <el-tabs v-model="activeTab">
      <!-- ==================== 报告推送列表 ==================== -->
      <el-tab-pane label="报告推送" name="push">
        <!-- 顶部操作栏：扫描索引 + 批量上传推送 -->
        <div class="action-bar">
          <el-button type="primary" plain :loading="scanning" @click="handleScan">
            <el-icon><Search /></el-icon>扫描/匹配报告文件
          </el-button>
          <el-button
            v-if="auth.hasPermission('reportpush:upload') && auth.hasPermission('reportpush:push')"
            type="success"
            :disabled="selectedRows.length === 0"
            :loading="batchSubmitting"
            @click="handleBatchUploadPush"
          >
            <el-icon><Promotion /></el-icon>一键上传并推送已匹配项{{ selectedRows.length ? `（已选 ${selectedRows.length} 项）` : '' }}
          </el-button>
          <span class="index-tip">
            <template v-if="indexStatus.lastScanTime">
              <el-icon><FolderOpened /></el-icon>
              索引：{{ indexStatus.fileCount }} 个 PDF · 上次扫描 {{ indexStatus.lastScanTime }}
            </template>
            <el-tag v-else type="warning" size="small" effect="plain">报告索引未初始化，请先点击「扫描/匹配报告文件」</el-tag>
          </span>
        </div>

        <!-- 查询条件 -->
        <div class="filter-bar">
          <el-select v-model="query.agentName" placeholder="机构" clearable filterable style="width: 240px" @change="onAgentChange">
            <el-option v-for="a in agents" :key="a" :label="a" :value="a" />
          </el-select>
          <el-select v-model="query.seller" placeholder="销售" clearable filterable style="width: 160px">
            <el-option v-for="s in sellers" :key="s" :label="s" :value="s" />
          </el-select>
          <el-select v-model="query.status" placeholder="推送状态" clearable style="width: 140px">
            <el-option label="未上传" :value="0" />
            <el-option label="已上传" :value="1" />
            <el-option label="推送成功" :value="2" />
            <el-option label="推送失败" :value="3" />
          </el-select>
          <el-input v-model="query.nameKeyword" placeholder="姓名" clearable style="width: 130px" @keyup.enter="search" />
          <el-input v-model="query.sampleCodeKeyword" placeholder="采样编码" clearable style="width: 170px" @keyup.enter="search" />
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="到达日期起"
            end-placeholder="到达日期止"
            value-format="YYYY-MM-DD"
            style="width: 260px"
          />
          <el-button type="primary" @click="search">
            <el-icon><Search /></el-icon>查询
          </el-button>
          <el-button @click="resetQuery">重置</el-button>
        </div>

        <!-- 订单列表 -->
        <div class="table-card">
          <el-table :data="rows" v-loading="loading" style="width: 100%" @selection-change="onSelectionChange">
            <el-table-column type="selection" width="45" :selectable="rowSelectable" />
            <el-table-column prop="sampleCode" label="采样编码" min-width="140" show-overflow-tooltip />
            <el-table-column prop="patientName" label="姓名" width="100" show-overflow-tooltip />
            <el-table-column prop="contactInfo" label="手机号" width="130" show-overflow-tooltip>
              <template #default="scope">{{ scope.row.contactInfo || '-' }}</template>
            </el-table-column>
            <el-table-column prop="agentName" label="机构" min-width="170" show-overflow-tooltip />
            <el-table-column label="医院编号" width="100">
              <template #default="scope">
                <el-tag v-if="scope.row.hospitalId" size="small" type="warning" effect="plain">{{ scope.row.hospitalId }}</el-tag>
                <el-tag v-else size="small" type="danger" effect="plain">未分配</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sellerName" label="销售" width="100" show-overflow-tooltip />
            <el-table-column prop="arriveDate" label="到达日期" width="110" />
            <el-table-column label="本地报告文件" min-width="200">
              <template #default="scope">
                <template v-if="scope.row.indexReady === false">
                  <el-tag type="warning" size="small" effect="plain">未扫描</el-tag>
                </template>
                <template v-else-if="scope.row.matchedFile">
                  <el-tag :type="isWeakMatch(scope.row) ? 'warning' : 'success'" size="small" effect="plain">
                    {{ isWeakMatch(scope.row) ? '🟡 弱匹配' : '🟢 已找到' }}
                  </el-tag>
                  <el-tooltip v-if="scope.row.matchedFiles && scope.row.matchedFiles.length > 0" placement="top">
                    <template #content>
                      <div v-for="f in scope.row.matchedFiles" :key="f" class="file-tip">{{ f }}</div>
                    </template>
                    <span class="file-name">{{ scope.row.matchedFile }}</span>
                  </el-tooltip>
                  <el-tag v-if="scope.row.matchMethod" size="small" type="info" effect="plain" class="match-method">
                    {{ scope.row.matchMethod }}
                  </el-tag>
                </template>
                <template v-else>
                  <el-tag type="danger" size="small" effect="plain">🔴 未匹配到报告</el-tag>
                </template>
              </template>
            </el-table-column>
            <el-table-column label="已上传报告" min-width="150">
              <template #default="scope">
                <template v-if="scope.row.fileUrl">
                  <el-button link type="primary" @click="downloadReport(scope.row)">
                    <el-icon><Download /></el-icon>{{ scope.row.fileName }}
                  </el-button>
                </template>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="推送状态" width="110">
              <template #default="scope">
                <el-tooltip v-if="scope.row.failReason" placement="top">
                  <template #content>
                    <div class="file-tip" style="max-width: 380px">{{ scope.row.failReason }}</div>
                  </template>
                  <el-tag :type="statusMeta(scope.row.pushStatus).type" size="small">
                    {{ statusMeta(scope.row.pushStatus).label }}
                  </el-tag>
                </el-tooltip>
                <el-tag v-else :type="statusMeta(scope.row.pushStatus).type" size="small">
                  {{ statusMeta(scope.row.pushStatus).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="推送时间" width="160">
              <template #default="scope">{{ scope.row.pushTime || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="230" fixed="right">
              <template #default="scope">
                <el-button
                  v-if="auth.hasPermission('reportpush:upload') && scope.row.pushStatus === 0"
                  link
                  type="primary"
                  :disabled="!scope.row.matchedFile && scope.row.detectedCount === 0"
                  @click="openConfirmUpload(scope.row)"
                >
                  <el-icon><Upload /></el-icon>确认上传
                </el-button>
                <el-button
                  v-if="auth.hasPermission('reportpush:push') && scope.row.pushStatus !== 0"
                  link
                  type="success"
                  @click="handlePush(scope.row)"
                >
                  <el-icon><Promotion /></el-icon>{{ scope.row.pushStatus === 3 ? '重新推送' : '推送' }}
                </el-button>
                <el-button
                  v-if="auth.hasPermission('reportpush:delete') && scope.row.pushStatus !== 0"
                  link
                  type="danger"
                  @click="handleDelete(scope.row)"
                >
                  <el-icon><Delete /></el-icon>删除
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无订单数据" />
            </template>
          </el-table>

          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="query.page"
              v-model:page-size="query.size"
              :total="total"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              @current-change="loadOrders"
              @size-change="loadOrders"
            />
          </div>
        </div>
      </el-tab-pane>

      <!-- ==================== 机构绑定管理（超管） ==================== -->
      <el-tab-pane v-if="auth.hasPermission('reportpush:org:manage')" label="机构绑定管理" name="org">
        <div class="filter-bar">
          <el-button type="primary" @click="openBindingDialog()">
            <el-icon><Plus /></el-icon>新增绑定
          </el-button>
          <el-button :loading="loadingBindings" @click="loadBindings">刷新</el-button>
        </div>
        <div class="table-card">
          <el-table :data="bindings" v-loading="loadingBindings" style="width: 100%">
            <el-table-column prop="displayName" label="用户姓名" min-width="120" />
            <el-table-column prop="username" label="用户名" min-width="130" />
            <el-table-column prop="agentName" label="机构" min-width="220" show-overflow-tooltip />
            <el-table-column label="绑定时间" width="170">
              <template #default="scope">{{ formatTime(scope.row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="scope">
                <el-button link type="danger" @click="handleRemoveBinding(scope.row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无绑定数据" />
            </template>
          </el-table>
        </div>
      </el-tab-pane>

      <!-- ==================== 医院编号管理（超管） ==================== -->
      <el-tab-pane v-if="auth.hasPermission('reportpush:org:manage')" label="医院编号管理" name="hospital">
        <div class="filter-bar">
          <el-button type="primary" @click="openHospitalDialog()">
            <el-icon><Plus /></el-icon>新增医院编号
          </el-button>
          <el-button :loading="loadingHospitals" @click="loadHospitals">刷新</el-button>
        </div>
        <div class="table-card">
          <el-table :data="hospitals" v-loading="loadingHospitals" style="width: 100%">
            <el-table-column prop="hospitalId" label="医院编号" width="140" />
            <el-table-column prop="agentName" label="机构" min-width="260" show-overflow-tooltip />
            <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
            <el-table-column label="更新时间" width="170">
              <template #default="scope">{{ formatTime(scope.row.updatedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="scope">
                <el-button link type="primary" @click="openHospitalDialog(scope.row)">编辑</el-button>
                <el-button link type="danger" @click="handleRemoveHospital(scope.row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无医院编号映射，请为机构分配编号（桶内按医院编号分目录）" />
            </template>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 确认上传对话框（目录下多个 PDF 时选择） -->
    <el-dialog v-model="uploadVisible" title="确认上传报告" width="480px" :close-on-click-modal="false">
      <el-form label-width="100px">
        <el-form-item label="采样编码">
          <el-input :model-value="uploadForm.sampleCode" disabled />
        </el-form-item>
        <el-form-item label="报告文件" required>
          <el-select v-model="uploadForm.fileName" placeholder="请选择报告文件" style="width: 100%">
            <el-option v-for="f in uploadForm.files" :key="f" :label="f" :value="f" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitConfirmUpload">确认上传</el-button>
      </template>
    </el-dialog>

    <!-- 机构绑定对话框 -->
    <el-dialog v-model="bindingDialogVisible" title="新增机构绑定" width="480px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="用户" required>
          <el-select v-model="bindingForm.userId" placeholder="选择销售用户" filterable style="width: 100%">
            <el-option
              v-for="u in users"
              :key="u.id"
              :label="`${u.displayName || u.username}（${u.username}）`"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="机构" required>
          <el-select v-model="bindingForm.agentName" placeholder="选择机构" filterable style="width: 100%">
            <el-option v-for="a in agents" :key="a" :label="a" :value="a" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bindingDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitBinding">保存</el-button>
      </template>
    </el-dialog>

    <!-- 医院编号对话框 -->
    <el-dialog v-model="hospitalDialogVisible" :title="hospitalForm.id ? '编辑医院编号' : '新增医院编号'" width="480px" :close-on-click-modal="false">
      <el-form label-width="90px">
        <el-form-item label="医院编号" required>
          <el-input v-model="hospitalForm.hospitalId" placeholder="如 H001（桶内目录名，字母/数字/._-）" />
        </el-form-item>
        <el-form-item label="机构" required>
          <el-select v-model="hospitalForm.agentName" placeholder="选择机构" filterable style="width: 100%">
            <el-option v-for="a in agents" :key="a" :label="a" :value="a" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="hospitalForm.remark" placeholder="备注信息（可选）" />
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
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Upload, Search, Download, Delete, Promotion, FolderOpened } from '@element-plus/icons-vue'
import { useAuthStore } from '../../store/authStore.js'
import {
  fetchPushOrders,
  fetchAgents,
  fetchSellers,
  confirmUploadReport,
  pushReport,
  deletePushRecord,
  scanReportFiles,
  fetchIndexStatus,
  batchUploadPush,
  fetchOrgBindings,
  addOrgBinding,
  removeOrgBinding,
  fetchHospitals,
  addHospital,
  updateHospital,
  removeHospital,
} from '../../api/reportPushApi.js'
import { fetchUsers } from '../../api/systemApi.js'

const auth = useAuthStore()

const activeTab = ref('push')
const loading = ref(false)
const submitting = ref(false)
const loadingBindings = ref(false)
const loadingHospitals = ref(false)

// ---------- 报告文件索引 & 批量操作 ----------
const scanning = ref(false)
const batchSubmitting = ref(false)
const selectedRows = ref([])
const indexStatus = reactive({ scanning: false, fileCount: 0, lastScanTime: '', rootPath: '', rootExists: false })

// ---------- 订单列表 ----------
const agents = ref([])
const sellers = ref([])
const rows = ref([])
const total = ref(0)
const dateRange = ref(null)
const query = reactive({
  agentName: '',
  seller: '',
  status: null,
  nameKeyword: '',
  sampleCodeKeyword: '',
  page: 1,
  size: 20,
})

const STATUS_META = {
  0: { label: '未上传', type: 'info' },
  1: { label: '已上传', type: 'primary' },
  2: { label: '推送成功', type: 'success' },
  3: { label: '推送失败', type: 'danger' },
}
function statusMeta(s) {
  return STATUS_META[s] || { label: '未知', type: 'info' }
}

async function loadAgents() {
  try {
    const res = await fetchAgents()
    agents.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载机构列表失败：' + (e.response?.data?.msg || e.message))
  }
}

async function loadSellers(agentName) {
  try {
    const res = await fetchSellers(agentName || '')
    sellers.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载销售列表失败：' + (e.response?.data?.msg || e.message))
  }
}

function onAgentChange() {
  query.seller = ''
  loadSellers(query.agentName)
}

async function loadOrders() {
  loading.value = true
  try {
    const params = {
      ...query,
      startDate: dateRange.value?.[0] || '',
      endDate: dateRange.value?.[1] || '',
    }
    const res = await fetchPushOrders(params)
    const page = (res && res.data) || { records: [], total: 0 }
    rows.value = page.records || []
    total.value = page.total || 0
  } catch (e) {
    ElMessage.error('查询订单失败：' + (e.response?.data?.msg || e.message))
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  loadOrders()
}

// ---------- 扫描索引 / 批量上传推送 ----------

function rowSelectable(row) {
  // 仅「未上传且强匹配（采样编码/编码段命中）」的行可勾选批量上传；
  // 仅姓名命中的弱匹配（姓名可能重名）请单行人工确认后再上传
  return row.pushStatus === 0 && !!row.matchedFile && !isWeakMatch(row)
}

function isWeakMatch(row) {
  // 仅姓名命中（含 Agent-姓名）属低置信：采样编码（sample_id）才是唯一标识，
  // 姓名可能重名，需人工确认；编码段/采样编码命中则为强匹配
  const m = row.matchMethod || ''
  return m.indexOf('姓名') >= 0 && m.indexOf('编码') < 0
}

function onSelectionChange(rows) {
  selectedRows.value = rows
}

async function loadIndexStatus() {
  try {
    const res = await fetchIndexStatus()
    Object.assign(indexStatus, (res && res.data) || {})
  } catch (e) {
    // 索引状态加载失败不阻塞页面
  }
}

async function handleScan() {
  scanning.value = true
  try {
    const res = await scanReportFiles()
    const st = (res && res.data) || {}
    Object.assign(indexStatus, st)
    ElMessage.success(`扫描完成：共 ${st.fileCount || 0} 个 PDF 文件`)
    await loadOrders()
  } catch (e) {
    ElMessage.error('扫描失败：' + (e.response?.data?.msg || e.message))
  } finally {
    scanning.value = false
  }
}

async function handleBatchUploadPush() {
  const codes = selectedRows.value.map((r) => r.sampleCode)
  if (codes.length === 0) return ElMessage.warning('请先勾选订单')
  try {
    await ElMessageBox.confirm(
      `确定一键上传并推送 ${codes.length} 条订单的报告吗？\n系统将自动为每条订单匹配报告文件（采样编码+姓名双重校验）并推送给医院。`,
      '批量上传推送确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  batchSubmitting.value = true
  try {
    const res = await batchUploadPush(codes)
    const items = (res && res.data) || []
    const ok = items.filter((i) => i.success && i.pushStatus === 2).length
    const uploaded = items.filter((i) => i.success && i.pushStatus !== 2).length
    const failed = items.filter((i) => !i.success)
    if (failed.length > 0) {
      const fails = failed.map((i) => `${i.sampleCode}：${i.message}`)
      ElMessageBox.alert(
        `成功推送 ${ok} 条，上传但推送失败 ${uploaded} 条，失败 ${failed.length} 条\n\n${fails.join('\n')}`,
        '批量处理结果',
        { type: 'warning', confirmButtonText: '知道了' }
      )
    } else {
      ElMessage.success(`批量处理完成：成功推送 ${ok} 条` + (uploaded ? `，${uploaded} 条已上传但推送失败` : ''))
    }
    await loadOrders()
  } catch (e) {
    ElMessage.error('批量操作失败：' + (e.response?.data?.msg || e.message))
  } finally {
    batchSubmitting.value = false
  }
}

function resetQuery() {
  query.agentName = ''
  query.seller = ''
  query.status = null
  query.nameKeyword = ''
  query.sampleCodeKeyword = ''
  dateRange.value = null
  query.page = 1
  loadOrders()
}

// ---------- 确认上传 ----------
const uploadVisible = ref(false)
const uploadForm = reactive({ sampleCode: '', fileName: '', files: [] })

function openConfirmUpload(row) {
  // 优先使用索引智能匹配结果，无匹配时退回旧目录检测结果
  const files = row.matchedFiles && row.matchedFiles.length > 0 ? row.matchedFiles : row.detectedFiles || []
  if (files.length === 0) {
    ElMessage.warning('未匹配到本地报告文件（' + row.sampleCode + '），请先扫描或手动检查报告目录')
    return
  }
  if (files.length === 1) {
    ElMessageBox.confirm(`确认上传报告「${files[0]}」吗？`, '确认上传', { type: 'info' })
      .then(() => doConfirmUpload(row.sampleCode, files[0]))
      .catch(() => {})
    return
  }
  uploadForm.sampleCode = row.sampleCode
  uploadForm.files = files
  uploadForm.fileName = files[0]
  uploadVisible.value = true
}

async function doConfirmUpload(sampleCode, fileName) {
  submitting.value = true
  try {
    await confirmUploadReport(sampleCode, fileName)
    ElMessage.success('报告上传成功')
    uploadVisible.value = false
    await loadOrders()
  } catch (e) {
    ElMessage.error('上传失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

async function submitConfirmUpload() {
  if (!uploadForm.fileName) return ElMessage.warning('请选择报告文件')
  await doConfirmUpload(uploadForm.sampleCode, uploadForm.fileName)
}

// ---------- 推送 ----------
async function handlePush(row) {
  try {
    await ElMessageBox.confirm(
      `确定将报告推送给医院吗？\n采样编码：${row.sampleCode}\n姓名：${row.patientName}`,
      row.pushStatus === 3 ? '重新推送' : '推送确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    const res = await pushReport(row.sampleCode)
    const updated = (res && res.data) || {}
    if (updated.pushStatus === 2) {
      ElMessage.success('推送成功')
    } else {
      ElMessage.warning('推送失败：' + (updated.failReason || '未知原因'))
    }
    await loadOrders()
  } catch (e) {
    ElMessage.error('推送失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

// ---------- 删除 ----------
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.sampleCode}」的报告记录吗？删除后需重新上传。`,
      '删除确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await deletePushRecord(row.sampleCode)
    ElMessage.success('删除成功')
    await loadOrders()
  } catch (e) {
    ElMessage.error('删除失败：' + (e.response?.data?.msg || e.message))
  }
}

// ---------- 下载 ----------
function downloadReport(row) {
  if (row.fileUrl) {
    window.open(row.fileUrl, '_blank')
  } else {
    ElMessage.warning('该报告暂无可用的下载链接')
  }
}

// ---------- 机构绑定管理 ----------
const bindings = ref([])
const users = ref([])
const bindingDialogVisible = ref(false)
const bindingForm = reactive({ userId: null, agentName: '' })

async function loadBindings() {
  loadingBindings.value = true
  try {
    const res = await fetchOrgBindings()
    bindings.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载绑定列表失败：' + (e.response?.data?.msg || e.message))
  } finally {
    loadingBindings.value = false
  }
}

async function loadUsers() {
  try {
    const res = await fetchUsers('')
    users.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载用户列表失败：' + (e.response?.data?.msg || e.message))
  }
}

function openBindingDialog() {
  bindingForm.userId = null
  bindingForm.agentName = ''
  bindingDialogVisible.value = true
}

async function submitBinding() {
  if (!bindingForm.userId) return ElMessage.warning('请选择用户')
  if (!bindingForm.agentName) return ElMessage.warning('请选择机构')
  submitting.value = true
  try {
    await addOrgBinding({ ...bindingForm })
    ElMessage.success('绑定成功')
    bindingDialogVisible.value = false
    await loadBindings()
  } catch (e) {
    ElMessage.error('绑定失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

async function handleRemoveBinding(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.displayName} ↔ ${row.agentName}」的绑定吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await removeOrgBinding(row.userId, row.agentName)
    ElMessage.success('删除成功')
    await loadBindings()
  } catch (e) {
    ElMessage.error('删除失败：' + (e.response?.data?.msg || e.message))
  }
}

// ---------- 医院编号管理 ----------
const hospitals = ref([])
const hospitalDialogVisible = ref(false)
const hospitalForm = reactive({ id: null, hospitalId: '', agentName: '', remark: '' })

async function loadHospitals() {
  loadingHospitals.value = true
  try {
    const res = await fetchHospitals()
    hospitals.value = (res && res.data) || []
  } catch (e) {
    ElMessage.error('加载医院编号失败：' + (e.response?.data?.msg || e.message))
  } finally {
    loadingHospitals.value = false
  }
}

function openHospitalDialog(row) {
  hospitalForm.id = row?.id || null
  hospitalForm.hospitalId = row?.hospitalId || ''
  hospitalForm.agentName = row?.agentName || ''
  hospitalForm.remark = row?.remark || ''
  hospitalDialogVisible.value = true
}

async function submitHospital() {
  if (!hospitalForm.hospitalId.trim()) return ElMessage.warning('请输入医院编号')
  if (!hospitalForm.agentName) return ElMessage.warning('请选择机构')
  submitting.value = true
  try {
    if (hospitalForm.id) {
      await updateHospital({ ...hospitalForm })
      ElMessage.success('更新成功')
    } else {
      await addHospital({ ...hospitalForm })
      ElMessage.success('新增成功')
    }
    hospitalDialogVisible.value = false
    await loadHospitals()
  } catch (e) {
    ElMessage.error('保存失败：' + (e.response?.data?.msg || e.message))
  } finally {
    submitting.value = false
  }
}

async function handleRemoveHospital(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.hospitalId} ↔ ${row.agentName}」的编号映射吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await removeHospital(row.id)
    ElMessage.success('删除成功')
    await loadHospitals()
  } catch (e) {
    ElMessage.error('删除失败：' + (e.response?.data?.msg || e.message))
  }
}

// ---------- 工具 ----------
function formatTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

onMounted(async () => {
  await loadAgents()
  await loadSellers('')
  await loadIndexStatus()
  await loadOrders()
  if (auth.hasPermission('reportpush:org:manage')) {
    await loadBindings()
    await loadUsers()
    await loadHospitals()
  }
})
</script>

<style scoped>
.reportpush-page {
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

.action-bar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
  margin-bottom: 12px;
}

.index-tip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.match-method {
  margin-left: 6px;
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

.file-name {
  margin-left: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.file-tip {
  line-height: 1.6;
}
</style>
