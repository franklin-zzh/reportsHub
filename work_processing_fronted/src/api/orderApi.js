// 订单相关的 API 调用服务
import config, { getApiBaseUrl } from '../config/index.js'
import apiClient, { get, post } from './httpClient.js'

const BASE_URL = getApiBaseUrl()

/**
 * 分页获取订单列表信息
 * @param {number|null} serviceBillId - 可选的服务单ID，如果为空则忽略此条件
 * @param {string|null} patientName - 可选的患者姓名，如果为空则忽略此条件
 * @param {number} page - 页码（从1开始，默认为1）
 * @param {number} size - 每页大小（默认为10）
 * @returns {Promise} API 响应，包含分页数据
 */
export async function getOrderListPage(serviceBillId = null, patientName = null, page = 1, size = 10) {
  const params = {
    page,
    size,
  }
  if (serviceBillId) params.serviceBillId = serviceBillId
  if (patientName && patientName.trim()) params.patientName = patientName.trim()
  return get('/api/order/listPage', { params })
}

// getOrderDetail 函数已移除 - 前端现在使用 getOrderListPage 进行分页查询

/**
 * 确认样本接收
 * @param {string} serviceBillId - 服务单ID
 * @param {string} goodsCode - 产品编码（等同于limsTestCode检测编码）
 * @param {Array<string>} sampleCodeList - 样本编码列表
 * @returns {Promise} API 响应
 */
export async function confirmSampleReceived(serviceBillId, goodsCode, sampleCodeList) {
  const requestData = {
    serviceBillId,
    goodsCode,
    sampleCodeList
  }
  return post('/api/sample/confirm-received', requestData)
}

/**
 * 导出单个订单详情为Excel
 * @param {number} serviceBillId - 服务单ID
 * @returns {Promise<Blob>} Excel文件blob
 */
export async function exportSingleOrder(serviceBillId) {
  const response = await apiClient.get('/api/order/export/single', {
    params: { serviceBillId },
    responseType: 'blob',
  })
  return response.data
}

/**
 * 批量导出订单详情为Excel
 * @param {Array<number>} serviceBillIds - 服务单ID列表，为空时导出全部
 * @returns {Promise<Blob>} Excel文件blob
 */
export async function exportBatchOrders(serviceBillIds = null) {
  const response = await apiClient.post('/api/order/export/batch', serviceBillIds, {
    responseType: 'blob',
  })
  return response.data
}

/**
 * 导出全部订单详情为Excel
 * @returns {Promise<Blob>} Excel文件blob
 */
export async function exportAllOrders() {
  const response = await apiClient.get('/api/order/export/all', {
    responseType: 'blob',
  })
  return response.data
}

/**
 * 按时间范围导出订单详情为Excel
 * @param {string|null} yearMonth - 年月，格式：yyyy-MM，例如：2024-01（可选，如果提供则导出该月的所有订单）
 * @param {string|null} startTime - 开始时间，格式：yyyy-MM-dd HH:mm:ss（可选，与yearMonth二选一）
 * @param {string|null} endTime - 结束时间，格式：yyyy-MM-dd HH:mm:ss（可选，与yearMonth二选一）
 * @returns {Promise<Blob>} Excel文件blob
 */
export async function exportOrdersByTime(yearMonth = null, startTime = null, endTime = null) {
  const params = {}
  if (yearMonth) params.yearMonth = yearMonth
  if (startTime) params.startTime = startTime
  if (endTime) params.endTime = endTime
  const response = await apiClient.get('/api/order/export/byTime', {
    params,
    responseType: 'blob',
  })
  return response.data
}

/**
 * 上传文件
 * @param {File} file - 要上传的文件
 * @param {string} category - 文件分类，默认为"reports"
 * @returns {Promise} API 响应，包含文件URL
 */
export async function uploadFile(file, category = 'reports') {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('category', category)
  const response = await apiClient.post('/api/file/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return response.data
}

/**
 * 提交实验结果
 * @param {string} serviceBillId - 服务单ID
 * @param {string} goodsCode - 产品编码
 * @param {string} nodeCode - 节点编码
 * @param {Array<string>} sampleCodeList - 样本编码列表
 * @param {Array<object>} experimentResultDataList - 实验结果数据列表，包含sampleCode和reportAddress
 * @param {boolean} needBase64Convert - 是否需要base64转换，默认false
 * @returns {Promise} API 响应
 */
export async function submitExperimentResult(serviceBillId, goodsCode, nodeCode, sampleCodeList, experimentResultDataList, needBase64Convert = false) {
  const experimentResult = JSON.stringify(experimentResultDataList)
  const requestData = {
    serviceBillId,
    goodsCode,
    nodeCode,
    sampleCodeList,
    experimentResult,
    needBase64Convert
  }
  return post('/api/experiment/saveResult', requestData)
}

/**
 * 事务性提交实验结果（带文件上传）
 * 先验证 → 上传文件 → 提交实验结果，如果任何步骤失败则回滚
 * @param {string} serviceBillId - 服务单ID
 * @param {string} goodsCode - 产品编码
 * @param {string} nodeCode - 节点编码
 * @param {Array<string>} sampleCodeList - 样本编码列表
 * @param {Array<object>} experimentResultDataList - 实验结果数据列表，包含sampleCode和reportAddress
 * @param {Map<string, File>} sampleFiles - 样本文件映射：样本编码 -> 文件对象
 * @param {boolean} needBase64Convert - 是否需要base64转换，默认false
 * @returns {Promise} API 响应
 */
export async function submitExperimentResultWithFiles(serviceBillId, goodsCode, nodeCode, sampleCodeList, experimentResultDataList, sampleFiles, needBase64Convert = false) {
  const formData = new FormData()
  formData.append('serviceBillId', serviceBillId)
  formData.append('goodsCode', goodsCode)
  formData.append('nodeCode', nodeCode)
  formData.append('sampleCodeList', sampleCodeList.join(','))
  formData.append('experimentResultData', JSON.stringify(experimentResultDataList))
  formData.append('needBase64Convert', needBase64Convert.toString())
  for (const [sampleCode, file] of sampleFiles.entries()) {
    if (file) formData.append(`file_${sampleCode}`, file)
  }
  const response = await apiClient.post('/api/experiment/saveResultWithFiles', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return response.data
}

/**
 * 获取所有节点编码列表
 * @returns {Promise} API 响应，包含节点编码列表
 */
export async function getNodeNumberList() {
  return get('/api/node/list')
}