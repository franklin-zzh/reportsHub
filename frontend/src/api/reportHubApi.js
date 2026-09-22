import { get, post, put, del } from './httpClient.js'

// ==================== ReportHub 报告分发中台 API ====================

/**
 * 分页查询报告分发展板
 * @param params { sampleCodeKeyword, nameKeyword, agentName, status, page, size }
 */
export const fetchReportHubList = (params) => get('/api/reporthub/manage/reports', { params })

/**
 * 手动单条重新触发分发
 * @param targetId 投递目标 ID
 */
export const retryReportHubDispatch = (targetId) =>
  post(`/api/reporthub/manage/reports/${targetId}/retry`)

/**
 * 手动批量重新触发分发
 * @param targetIds 投递目标 ID 数组
 */
export const batchRetryReportHubDispatch = (targetIds) =>
  post('/api/reporthub/manage/reports/batch-retry', targetIds)

/**
 * 获取单条报告的历史投递尝试审计流水
 * @param targetId 投递目标 ID
 */
export const fetchDeliveryAttempts = (targetId) =>
  get(`/api/reporthub/manage/reports/${targetId}/attempts`)

/**
 * 获取每日对账统计总览
 * @param params { date: 'YYYY-MM-DD', hospitalId }
 */
export const fetchReconciliationSummary = (params) =>
  get('/api/reporthub/manage/reconciliation/summary', { params })

/**
 * 获取每日对账明细清单
 * @param params { date: 'YYYY-MM-DD', hospitalId, deliveryStatus }
 */
export const fetchReconciliationDetails = (params) =>
  get('/api/reporthub/manage/reconciliation/details', { params })

/**
 * 对账中心：一键重推指定日期异常失败报告
 * @param params { date: 'YYYY-MM-DD', hospitalId }
 */
export const batchRetryReconciliation = (params) =>
  post('/api/reporthub/manage/reconciliation/batch-retry', null, { params })

/**
 * 获取医院策略配置列表
 */
export const fetchHospitalConfigs = () =>
  get('/api/reporthub/manage/hospitals')

/**
 * 保存/更新医院策略配置
 */
export const saveHospitalConfig = (payload) =>
  post('/api/reporthub/manage/hospitals', payload)

/**
 * 删除医院策略配置
 */
export const deleteHospitalConfig = (id) =>
  del(`/api/reporthub/manage/hospitals/${id}`)
