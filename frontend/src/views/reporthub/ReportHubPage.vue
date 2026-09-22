<template>
  <div class="reporthub-page">
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">第三方报告分发中台 (ReportHub)</h1>
        <p class="page-desc">送检编号 ↔ 样本管编码双向翻译 · 阿里云OSS受控存储 · 极简 Webhook / 302只读直链 · 每日对账闭环</p>
      </div>
      <div class="header-right">
        <el-button :loading="loading" @click="refreshCurrentTab">
          <el-icon><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <!-- ==================== Tab 1: 报告分发展板 ==================== -->
      <el-tab-pane label="报告分发展板" name="dispatch">
        <!-- 顶部操作栏 -->
        <div class="action-bar">
          <el-button
            type="primary"
            :disabled="selectedTargetIds.length === 0"
            :loading="batchRetrying"
            @click="handleBatchRetry"
          >
            <el-icon><Promotion /></el-icon>批量重新分发{{ selectedTargetIds.length ? ` (${selectedTargetIds.length}项)` : '' }}
          </el-button>
          <span class="hub-tip">
            <el-icon><InfoFilled /></el-icon>
            支持按医院条码（样本管编码）与富玛特送检编号联合定位；只读链接无需下载即可由院内直接查阅。
          </span>
        </div>

        <!-- 筛选栏 -->
        <div class="filter-bar">
          <el-input v-model="query.sampleCodeKeyword" placeholder="送检编号" clearable style="width: 170px" @keyup.enter="searchReports" />
          <el-input v-model="query.tubeIdKeyword" placeholder="样本管编码 (条码)" clearable style="width: 180px" @keyup.enter="searchReports" />
          <el-input v-model="query.nameKeyword" placeholder="患者姓名" clearable style="width: 130px" @keyup.enter="searchReports" />
          <el-select v-model="query.agentName" placeholder="所属机构" clearable filterable style="width: 220px">
            <el-option v-for="a in agentOptions" :key="a" :label="a" :value="a" />
          </el-select>
          <el-select v-model="query.status" placeholder="投递状态" clearable style="width: 150px">
            <el-option label="待分发 (PENDING)" value="PENDING" />
            <el-option label="发送中 (SENDING)" value="SENDING" />
            <el-option label="已送达 (NOTIFIED)" value="NOTIFIED" />
            <el-option label="LIS已确认 (ACKED)" value="ACKED" />
            <el-option label="重试中 (RETRY)" value="RETRY_SCHEDULED" />
            <el-option label="失败死信 (DEAD)" value="DEAD" />
          </el-select>
          <el-button type="primary" @click="searchReports">
            <el-icon><Search /></el-icon>查询
          </el-button>
          <el-button @click="resetReportQuery">重置</el-button>
        </div>

        <!-- 展板表格 -->
        <div class="table-card">
          <el-table
            :data="reports"
            v-loading="loading"
            style="width: 100%"
            @selection-change="onReportSelectionChange"
          >
            <el-table-column type="selection" width="45" :selectable="(row) => !!row.targetId" />
            <el-table-column prop="sampleCode" label="送检编号" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="mono-code">{{ row.sampleCode }}</span>
                <el-tag v-if="row.version > 1" size="small" type="warning" style="margin-left: 4px">v{{ row.version }}修订</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="tubeId" label="样本管编码 (医院条码)" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">
                <span class="mono-code font-bold">{{ row.tubeId || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="patientName" label="姓名" width="95" show-overflow-tooltip />
            <el-table-column prop="agentName" label="机构 / 医院" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">
                <div>{{ row.agentName }}</div>
                <div v-if="row.hospitalName" class="sub-text">{{ row.hospitalName }} ({{ row.hospitalId }})</div>
              </template>
            </el-table-column>
            <el-table-column prop="testItem" label="检测项目" min-width="140" show-overflow-tooltip />
            <el-table-column label="投递状态" width="130">
              <template #default="{ row }">
                <el-tag :type="getStatusTagType(row.deliveryStatus)" effect="light">
                  {{ formatStatus(row.deliveryStatus) }}
                </el-tag>
                <div v-if="row.retryCount > 0" class="sub-text">重试 {{ row.retryCount }} 次</div>
              </template>
            </el-table-column>
            <el-table-column label="文件资产" min-width="140">
              <template #default="{ row }">
                <el-tag v-if="row.isDigitallySigned" size="small" type="success" effect="plain">🔏 CA签章母档</el-tag>
                <el-tag v-else size="small" type="info" effect="plain">
                  {{ row.fileSize ? formatBytes(row.fileSize) : '已压缩' }}
                </el-tag>
                <el-tooltip v-if="row.reportPath" :content="row.reportPath" placement="top" :show-after="200">
                  <div class="sub-text" style="cursor: pointer; color: #409EFF; margin-top: 3px" @click="handleCopyText(row.reportPath, '物理路径')">
                    📁 本地物理路径
                  </div>
                </el-tooltip>
              </template>
            </el-table-column>
            <el-table-column prop="fetchedCount" label="查阅次数" width="90" align="center">
              <template #default="{ row }">
                <el-badge :value="row.fetchedCount || 0" :type="row.fetchedCount > 0 ? 'primary' : 'info'" />
              </template>
            </el-table-column>
            <el-table-column prop="updatedAt" label="更新时间" width="155" show-overflow-tooltip />
            <el-table-column label="操作" width="220" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="handlePreview(row)">
                  预览
                </el-button>
                <el-button link type="primary" size="small" @click="handleCopyLink(row)">
                  复制直链
                </el-button>
                <el-button
                  link
                  type="warning"
                  size="small"
                  :disabled="!row.targetId"
                  @click="handleRetrySingle(row)"
                >
                  重推
                </el-button>
                <el-button
                  link
                  type="info"
                  size="small"
                  :disabled="!row.targetId"
                  @click="handleShowAttempts(row)"
                >
                  流水
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-bar">
            <el-pagination
              v-model:current-page="reportPage"
              v-model:page-size="reportSize"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next, jumper"
              :total="reportTotal"
              @size-change="loadReports"
              @current-change="loadReports"
            />
          </div>
        </div>
      </el-tab-pane>

      <!-- ==================== Tab 2: 每日对账中心 ==================== -->
      <el-tab-pane label="每日对账中心" name="reconciliation">
        <div class="recon-filter-bar">
          <el-date-picker
            v-model="reconDate"
            type="date"
            placeholder="选择对账日期"
            value-format="YYYY-MM-DD"
            :clearable="false"
            style="width: 170px"
            @change="loadReconciliation"
          />
          <el-select v-model="reconHospitalId" placeholder="全部医院" clearable filterable style="width: 220px" @change="loadReconciliation">
            <el-option v-for="h in hospitalConfigs" :key="h.hospitalId" :label="`${h.hospitalName} (${h.hospitalId})`" :value="h.hospitalId" />
          </el-select>
          <el-button type="primary" @click="loadReconciliation">
            <el-icon><Search /></el-icon>对账核验
          </el-button>
          <el-button type="danger" plain :loading="batchReconRetrying" @click="handleBatchReconRetry">
            <el-icon><RefreshRight /></el-icon>一键重推当日全部异常报告
          </el-button>
        </div>

        <!-- 核心指标卡片 -->
        <div class="metric-cards">
          <el-card class="metric-card" shadow="hover">
            <div class="metric-title">当日应发报告总数</div>
            <div class="metric-value">{{ reconMetrics.totalCount }}</div>
            <div class="metric-sub">覆盖全部最新签发版本</div>
          </el-card>
          <el-card class="metric-card card-success" shadow="hover">
            <div class="metric-title">医院已回执 (ACKED)</div>
            <div class="metric-value text-success">{{ reconMetrics.ackedCount }}</div>
            <div class="metric-sub">医院 LIS 最终业务确认落库</div>
          </el-card>
          <el-card class="metric-card card-primary" shadow="hover">
            <div class="metric-title">网络已送达 (NOTIFIED)</div>
            <div class="metric-value text-primary">{{ reconMetrics.notifiedCount }}</div>
            <div class="metric-sub">接口调用成功待业务回执</div>
          </el-card>
          <el-card class="metric-card card-warning" shadow="hover">
            <div class="metric-title">重试/待发中</div>
            <div class="metric-value text-warning">{{ reconMetrics.pendingCount }}</div>
            <div class="metric-sub">处于退避重试或排队队列</div>
          </el-card>
          <el-card class="metric-card card-danger" shadow="hover">
            <div class="metric-title">异常失败死信 (DEAD)</div>
            <div class="metric-value text-danger">{{ reconMetrics.deadCount }}</div>
            <div class="metric-sub">需人工介入排障</div>
          </el-card>
          <el-card class="metric-card" shadow="hover">
            <div class="metric-title">交付成功率</div>
            <div class="metric-value">{{ reconMetrics.successRate }}%</div>
            <div class="metric-sub">已确认 + 已送达占比</div>
          </el-card>
        </div>

        <!-- 医院汇总与明细 -->
        <div class="table-card">
          <div class="table-header-title">医院对账汇总表</div>
          <el-table :data="reconSummaries" v-loading="reconLoading" style="width: 100%">
            <el-table-column prop="hospitalId" label="医院编号" width="130" />
            <el-table-column prop="hospitalName" label="医院名称" min-width="180" />
            <el-table-column prop="agentName" label="对应机构" min-width="160" />
            <el-table-column prop="totalCount" label="应发总数" width="100" align="center" />
            <el-table-column prop="ackedCount" label="已回执(ACK)" width="110" align="center">
              <template #default="{ row }">
                <span class="text-success font-bold">{{ row.ackedCount }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="notifiedCount" label="已送达" width="100" align="center">
              <template #default="{ row }">
                <span class="text-primary">{{ row.notifiedCount }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="pendingCount" label="重试中" width="100" align="center" />
            <el-table-column prop="deadCount" label="异常死信" width="100" align="center">
              <template #default="{ row }">
                <span :class="row.deadCount > 0 ? 'text-danger font-bold' : ''">{{ row.deadCount }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="totalFetchedCount" label="查阅总次数" width="100" align="center" />
            <el-table-column label="交付率" width="110" align="center">
              <template #default="{ row }">
                <el-progress
                  :percentage="row.successRate || 0"
                  :status="row.successRate >= 95 ? 'success' : (row.successRate >= 80 ? 'warning' : 'exception')"
                />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="viewHospitalReconDetails(row)">
                  查看明细
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>

      <!-- ==================== Tab 3: 医院对接配置 ==================== -->
      <el-tab-pane label="医院策略中心" name="hospitals">
        <div class="action-bar">
          <el-button type="primary" @click="openHospitalDialog()">
            <el-icon><Plus /></el-icon>新增医院对接配置
          </el-button>
          <span class="hub-tip">
            配置不同医院的分发模式 (PUSH主动推 / PULL医院拉取)、Webhook 接口地址与安全鉴权密钥。
          </span>
        </div>

        <div class="table-card">
          <el-table :data="hospitalConfigs" v-loading="hospLoading" style="width: 100%">
            <el-table-column prop="hospitalId" label="医院编号" width="130" />
            <el-table-column prop="hospitalName" label="医院全称" min-width="160" />
            <el-table-column prop="agentName" label="绑定机构名" min-width="160" />
            <el-table-column prop="dispatchMode" label="分发模式" width="110">
              <template #default="{ row }">
                <el-tag :type="row.dispatchMode === 'PUSH' ? 'primary' : 'success'">
                  {{ row.dispatchMode === 'PUSH' ? '主动推送' : '被动拉取' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="pushUrl" label="Webhook 推送地址" min-width="240" show-overflow-tooltip />
            <el-table-column prop="authPolicy" label="鉴权策略" width="130">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ row.authPolicy }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                  {{ row.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openHospitalDialog(row)">编辑</el-button>
                <el-popconfirm title="确认删除此医院分发策略吗？" @confirm="handleDeleteHospital(row.id)">
                  <template #reference>
                    <el-button link type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-tab-pane>
    </el-tabs>

    <!-- 投递流水审计抽屉 -->
    <el-drawer v-model="attemptDrawerVisible" title="投递尝试流水与报文审计" size="650px">
      <div v-loading="attemptsLoading" class="attempt-timeline">
        <div v-if="attempts.length === 0" class="empty-tip">暂无投递尝试记录</div>
        <el-timeline v-else>
          <el-timeline-item
            v-for="item in attempts"
            :key="item.id"
            :type="item.responseCode >= 200 && item.responseCode < 300 ? 'success' : 'danger'"
            :timestamp="item.createdAt"
            placement="top"
          >
            <div class="attempt-card">
              <div class="attempt-header">
                <span class="attempt-badge">第 {{ item.attemptSeq }} 次尝试</span>
                <el-tag :type="item.responseCode >= 200 && item.responseCode < 300 ? 'success' : 'danger'">
                  HTTP {{ item.responseCode || '异常' }}
                </el-tag>
                <span class="attempt-cost">耗时: {{ item.costMs }}ms</span>
              </div>
              <div class="attempt-row">
                <span class="label">请求地址:</span>
                <span class="val url-val">{{ item.requestUrl }}</span>
              </div>
              <div v-if="item.errorMessage" class="attempt-row error-box">
                <span class="label">异常摘要:</span>
                <span class="val text-danger">{{ item.errorMessage }}</span>
              </div>
              <el-collapse class="attempt-collapse">
                <el-collapse-item title="查看请求报文 (Payload)" name="req">
                  <pre class="json-code">{{ formatJson(item.requestPayload) }}</pre>
                </el-collapse-item>
                <el-collapse-item title="查看响应报文 (Response)" name="resp">
                  <pre class="json-code">{{ item.responsePayload || '无响应体' }}</pre>
                </el-collapse-item>
              </el-collapse>
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </el-drawer>

    <!-- 医院配置弹窗 -->
    <el-dialog v-model="hospitalDialogVisible" :title="hospitalForm.id ? '编辑医院策略' : '新增医院策略'" width="560px">
      <el-form ref="hospitalFormRef" :model="hospitalForm" :rules="hospitalRules" label-width="110px">
        <el-form-item label="医院唯一编号" prop="hospitalId">
          <el-input v-model="hospitalForm.hospitalId" placeholder="如 HOSP_001" :disabled="!!hospitalForm.id" />
        </el-form-item>
        <el-form-item label="医院全称" prop="hospitalName">
          <el-input v-model="hospitalForm.hospitalName" placeholder="如 锦州医科大学附属第一医院" />
        </el-form-item>
        <el-form-item label="绑定机构名" prop="agentName">
          <el-input v-model="hospitalForm.agentName" placeholder="必须与本地 samplelist.agent 严格一致" />
        </el-form-item>
        <el-form-item label="分发模式" prop="dispatchMode">
          <el-radio-group v-model="hospitalForm.dispatchMode">
            <el-radio value="PUSH">主动推送 (Webhook)</el-radio>
            <el-radio value="PULL">医院拉取 (API)</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="hospitalForm.dispatchMode === 'PUSH'" label="推送 Webhook" prop="pushUrl">
          <el-input v-model="hospitalForm.pushUrl" placeholder="https://his.hospital.com/api/lis/report_push" />
        </el-form-item>
        <el-form-item label="鉴权策略" prop="authPolicy">
          <el-select v-model="hospitalForm.authPolicy" style="width: 100%">
            <el-option label="HMAC-SHA256 签名" value="HMAC_SHA256" />
            <el-option label="固定 AppKey / Token" value="SIMPLE_KEY" />
          </el-select>
        </el-form-item>
        <el-form-item label="医院 AppKey" prop="appKey">
          <el-input v-model="hospitalForm.appKey" placeholder="默认与医院编号一致" />
        </el-form-item>
        <el-form-item label="医院 Secret" prop="appSecret">
          <el-input v-model="hospitalForm.appSecret" placeholder="签名密钥" />
        </el-form-item>
        <el-form-item label="超时时间(秒)" prop="pushTimeoutSec">
          <el-input-number v-model="hospitalForm.pushTimeoutSec" :min="1" :max="60" />
        </el-form-item>
        <el-form-item label="最大重试次数" prop="maxRetries">
          <el-input-number v-model="hospitalForm.maxRetries" :min="1" :max="10" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="hospitalForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注说明">
          <el-input v-model="hospitalForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="hospitalDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingHospital" @click="handleSaveHospital">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Refresh,
  Search,
  Promotion,
  Plus,
  InfoFilled,
  RefreshRight
} from '@element-plus/icons-vue'
import {
  fetchReportHubList,
  retryReportHubDispatch,
  batchRetryReportHubDispatch,
  fetchDeliveryAttempts,
  fetchReconciliationSummary,
  fetchReconciliationDetails,
  batchRetryReconciliation,
  fetchHospitalConfigs,
  saveHospitalConfig,
  deleteHospitalConfig
} from '@/api/reportHubApi'

const activeTab = ref('dispatch')
const loading = ref(false)

// ----------------------------------------------------
// Tab 1: 报告分发展板
// ----------------------------------------------------
const query = reactive({
  sampleCodeKeyword: '',
  tubeIdKeyword: '',
  nameKeyword: '',
  agentName: '',
  status: ''
})
const reportPage = ref(1)
const reportSize = ref(20)
const reportTotal = ref(0)
const reports = ref([])
const agentOptions = ref([])
const selectedTargetIds = ref([])
const batchRetrying = ref(false)

const loadReports = async () => {
  loading.value = true
  try {
    const res = await fetchReportHubList({
      page: reportPage.value,
      size: reportSize.value,
      sampleCodeKeyword: query.sampleCodeKeyword || undefined,
      tubeIdKeyword: query.tubeIdKeyword || undefined,
      nameKeyword: query.nameKeyword || undefined,
      agentName: query.agentName || undefined,
      deliveryStatus: query.status || undefined
    })
    if (res?.code === 200 && res.data) {
      reports.value = res.data.records || []
      reportTotal.value = res.data.total || 0
      // 提取机构列表
      const set = new Set(agentOptions.value)
      reports.value.forEach(r => { if (r.agentName) set.add(r.agentName) })
      agentOptions.value = Array.from(set)
    }
  } catch (e) {
    ElMessage.error('加载报告展板失败: ' + (e.message || '网络异常'))
  } finally {
    loading.value = false
  }
}

const searchReports = () => {
  reportPage.value = 1
  loadReports()
}

const resetReportQuery = () => {
  query.sampleCodeKeyword = ''
  query.tubeIdKeyword = ''
  query.nameKeyword = ''
  query.agentName = ''
  query.status = ''
  searchReports()
}

const onReportSelectionChange = (selection) => {
  selectedTargetIds.value = selection.map(s => s.targetId).filter(Boolean)
}

const handleBatchRetry = async () => {
  if (selectedTargetIds.value.length === 0) return
  batchRetrying.value = true
  try {
    const res = await batchRetryReportHubDispatch(selectedTargetIds.value)
    if (res?.code === 200) {
      ElMessage.success(`已触发 ${res.data || selectedTargetIds.value.length} 条报告的分发`)
      loadReports()
    }
  } catch (e) {
    ElMessage.error('批量重发失败: ' + (e.message || '异常'))
  } finally {
    batchRetrying.value = false
  }
}

const handleRetrySingle = async (row) => {
  try {
    const res = await retryReportHubDispatch(row.targetId)
    if (res?.code === 200) {
      ElMessage.success('已重新触发分发')
      loadReports()
    } else {
      ElMessage.warning(res?.message || '重发失败')
    }
  } catch (e) {
    ElMessage.error('重推异常: ' + e.message)
  }
}

const handlePreview = (row) => {
  const url = row.viewUrl || `/api/open/v1/reports/view?reportId=${encodeURIComponent(row.reportId)}`
  window.open(url, '_blank')
}

const handleCopyLink = (row) => {
  const fullUrl = `${window.location.origin}/api/open/v1/reports/view?hospitalId=${encodeURIComponent(row.hospitalId || '')}&barCode=${encodeURIComponent(row.tubeId || '')}`
  navigator.clipboard.writeText(fullUrl).then(() => {
    ElMessage.success('302 只读永久直链已复制到剪贴板')
  }).catch(() => {
    ElMessage.info('直链: ' + fullUrl)
  })
}

const handleCopyText = (text, label = '内容') => {
  if (!text) return
  navigator.clipboard.writeText(text).then(() => {
    ElMessage.success(`${label}已复制到剪贴板`)
  }).catch(() => {
    ElMessage.info(`${label}: ${text}`)
  })
}

// ----------------------------------------------------
// Tab 2: 每日对账中心
// ----------------------------------------------------
const reconDate = ref(new Date().toISOString().split('T')[0])
const reconHospitalId = ref('')
const reconLoading = ref(false)
const batchReconRetrying = ref(false)
const reconSummaries = ref([])
const reconMetrics = reactive({
  totalCount: 0,
  ackedCount: 0,
  notifiedCount: 0,
  pendingCount: 0,
  deadCount: 0,
  successRate: 0
})

const loadReconciliation = async () => {
  reconLoading.value = true
  try {
    const res = await fetchReconciliationSummary({
      date: reconDate.value,
      hospitalId: reconHospitalId.value || undefined
    })
    if (res?.code === 200) {
      reconSummaries.value = res.data || []
      // 统计汇总
      let total = 0, acked = 0, notified = 0, pending = 0, dead = 0
      reconSummaries.value.forEach(s => {
        total += (s.totalCount || 0)
        acked += (s.ackedCount || 0)
        notified += (s.notifiedCount || 0)
        pending += (s.pendingCount || 0)
        dead += (s.deadCount || 0)
      })
      reconMetrics.totalCount = total
      reconMetrics.ackedCount = acked
      reconMetrics.notifiedCount = notified
      reconMetrics.pendingCount = pending
      reconMetrics.deadCount = dead
      reconMetrics.successRate = total > 0 ? (((acked + notified) / total) * 100).toFixed(1) : 0
    }
  } catch (e) {
    ElMessage.error('加载对账数据失败: ' + e.message)
  } finally {
    reconLoading.value = false
  }
}

const handleBatchReconRetry = async () => {
  try {
    await ElMessageBox.confirm(
      `确认一键重推 ${reconDate.value} 全部未成功的报告吗？`,
      '对账批量补推确认',
      { type: 'warning' }
    )
    batchReconRetrying.value = true
    const res = await batchRetryReconciliation({
      date: reconDate.value,
      hospitalId: reconHospitalId.value || undefined
    })
    if (res?.code === 200) {
      ElMessage.success(`对账补推完成，已触发 ${res.data || 0} 条报告`)
      loadReconciliation()
    }
  } catch (e) {
    if (e !== 'cancel') {
      ElMessage.error('对账补推失败: ' + e.message)
    }
  } finally {
    batchReconRetrying.value = false
  }
}

const viewHospitalReconDetails = (row) => {
  query.agentName = row.agentName
  activeTab.value = 'dispatch'
  searchReports()
}

// ----------------------------------------------------
// Tab 3: 医院策略配置
// ----------------------------------------------------
const hospLoading = ref(false)
const hospitalConfigs = ref([])
const hospitalDialogVisible = ref(false)
const savingHospital = ref(false)
const hospitalFormRef = ref(null)
const hospitalForm = reactive({
  id: null,
  hospitalId: '',
  hospitalName: '',
  agentName: '',
  dispatchMode: 'PUSH',
  pushUrl: '',
  pushTimeoutSec: 5,
  maxRetries: 4,
  authPolicy: 'HMAC_SHA256',
  appKey: '',
  appSecret: '',
  status: 1,
  remark: ''
})

const hospitalRules = {
  hospitalId: [{ required: true, message: '请输入医院编号', trigger: 'blur' }],
  hospitalName: [{ required: true, message: '请输入医院名称', trigger: 'blur' }],
  agentName: [{ required: true, message: '请输入关联机构名', trigger: 'blur' }]
}

const loadHospitalConfigs = async () => {
  hospLoading.value = true
  try {
    const res = await fetchHospitalConfigs()
    if (res?.code === 200) {
      hospitalConfigs.value = res.data || []
    }
  } catch (e) {
    ElMessage.error('加载医院策略失败: ' + e.message)
  } finally {
    hospLoading.value = false
  }
}

const openHospitalDialog = (row = null) => {
  if (row) {
    Object.assign(hospitalForm, row)
  } else {
    Object.assign(hospitalForm, {
      id: null,
      hospitalId: '',
      hospitalName: '',
      agentName: '',
      dispatchMode: 'PUSH',
      pushUrl: '',
      pushTimeoutSec: 5,
      maxRetries: 4,
      authPolicy: 'HMAC_SHA256',
      appKey: '',
      appSecret: '',
      status: 1,
      remark: ''
    })
  }
  hospitalDialogVisible.value = true
}

const handleSaveHospital = async () => {
  if (!hospitalFormRef.value) return
  await hospitalFormRef.value.validate(async (valid) => {
    if (!valid) return
    savingHospital.value = true
    try {
      const res = await saveHospitalConfig(hospitalForm)
      if (res?.code === 200) {
        ElMessage.success('保存成功')
        hospitalDialogVisible.value = false
        loadHospitalConfigs()
      }
    } catch (e) {
      ElMessage.error('保存失败: ' + e.message)
    } finally {
      savingHospital.value = false
    }
  })
}

const handleDeleteHospital = async (id) => {
  try {
    const res = await deleteHospitalConfig(id)
    if (res?.code === 200) {
      ElMessage.success('删除成功')
      loadHospitalConfigs()
    }
  } catch (e) {
    ElMessage.error('删除异常: ' + e.message)
  }
}

// ----------------------------------------------------
// 投递流水审计抽屉
// ----------------------------------------------------
const attemptDrawerVisible = ref(false)
const attemptsLoading = ref(false)
const attempts = ref([])

const handleShowAttempts = async (row) => {
  attemptDrawerVisible.value = true
  attemptsLoading.value = true
  try {
    const res = await fetchDeliveryAttempts(row.targetId)
    if (res?.code === 200) {
      attempts.value = res.data || []
    }
  } catch (e) {
    ElMessage.error('加载投递流水失败: ' + e.message)
  } finally {
    attemptsLoading.value = false
  }
}

// ----------------------------------------------------
// 通用与工具函数
// ----------------------------------------------------
const onTabChange = (tab) => {
  if (tab === 'dispatch') loadReports()
  else if (tab === 'reconciliation') loadReconciliation()
  else if (tab === 'hospitals') loadHospitalConfigs()
}

const refreshCurrentTab = () => {
  onTabChange(activeTab.value)
}

const getStatusTagType = (status) => {
  switch (status) {
    case 'ACKED': return 'success'
    case 'NOTIFIED': return 'primary'
    case 'PENDING': return 'info'
    case 'RETRY_SCHEDULED': return 'warning'
    case 'DEAD': return 'danger'
    default: return 'info'
  }
}

const formatStatus = (status) => {
  switch (status) {
    case 'ACKED': return 'LIS已确认'
    case 'NOTIFIED': return '已送达待确认'
    case 'PENDING': return '待分发'
    case 'SENDING': return '发送中'
    case 'RETRY_SCHEDULED': return '等待重试'
    case 'DEAD': return '失败死信'
    default: return status || '未知'
  }
}

const formatBytes = (bytes) => {
  if (!bytes || bytes === 0) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i]
}

const formatJson = (str) => {
  if (!str) return '空'
  try {
    return JSON.stringify(JSON.parse(str), null, 2)
  } catch {
    return str
  }
}

onMounted(() => {
  loadReports()
  loadHospitalConfigs()
})
</script>

<style scoped>
.reporthub-page {
  padding: 20px 24px;
  background-color: #f6f8fa;
  min-height: calc(100vh - 60px);
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  color: #1f2328;
  margin: 0 0 4px 0;
}

.page-desc {
  font-size: 13px;
  color: #656d76;
  margin: 0;
}

.action-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.filter-bar, .recon-filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  padding: 14px 16px;
  background: #ffffff;
  border-radius: 8px;
  border: 1px solid #e1e4e8;
}

.hub-tip {
  font-size: 13px;
  color: #57606a;
  display: flex;
  align-items: center;
  gap: 4px;
}

.table-card {
  background: #ffffff;
  border-radius: 8px;
  border: 1px solid #e1e4e8;
  padding: 16px;
  margin-bottom: 16px;
}

.table-header-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 12px;
  color: #24292f;
}

.mono-code {
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
  font-size: 13px;
}

.font-bold {
  font-weight: 600;
}

.sub-text {
  font-size: 12px;
  color: #8c959f;
  margin-top: 2px;
}

.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.metric-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.metric-card {
  border-radius: 8px;
}

.metric-title {
  font-size: 13px;
  color: #57606a;
  margin-bottom: 8px;
}

.metric-value {
  font-size: 26px;
  font-weight: 700;
  color: #24292f;
  margin-bottom: 4px;
}

.metric-sub {
  font-size: 12px;
  color: #8c959f;
}

.text-success { color: #1a7f37 !important; }
.text-primary { color: #0969da !important; }
.text-warning { color: #bf8700 !important; }
.text-danger { color: #cf222e !important; }

.attempt-card {
  background: #f6f8fa;
  border: 1px solid #d0d7de;
  border-radius: 6px;
  padding: 12px;
}

.attempt-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.attempt-badge {
  font-weight: 600;
  font-size: 13px;
}

.attempt-cost {
  font-size: 12px;
  color: #656d76;
  margin-left: auto;
}

.attempt-row {
  font-size: 13px;
  margin-bottom: 6px;
  display: flex;
  align-items: flex-start;
  gap: 6px;
}

.url-val {
  word-break: break-all;
  font-family: monospace;
}

.error-box {
  background: #ffebe9;
  padding: 6px 8px;
  border-radius: 4px;
}

.attempt-collapse {
  margin-top: 8px;
  background: transparent;
}

.json-code {
  font-family: monospace;
  font-size: 12px;
  background: #24292e;
  color: #f6f8fa;
  padding: 10px;
  border-radius: 4px;
  overflow-x: auto;
  max-height: 200px;
}
</style>
