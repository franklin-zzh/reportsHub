import { get, post, put, del } from './httpClient.js'

// ==================== ReportPush 报告推送：订单 ====================

/**
 * 条件分页查询订单（seller/agentName/nameKeyword/sampleCodeKeyword/startDate/endDate/page/size）
 * 返回行含推送状态与本地报告文件检测结果
 */
export const fetchPushOrders = (params) => get('/api/reportpush/manage/orders', { params })

/**
 * 机构列表（筛选下拉；销售角色仅返回绑定机构）
 */
export const fetchAgents = () => get('/api/reportpush/manage/agents')

/**
 * 销售列表（可按机构过滤）
 */
export const fetchSellers = (agentName) => get('/api/reportpush/manage/sellers', { params: { agentName } })

/**
 * 确认上传：从服务器报告目录读取报告 → 上传 RustFS → 状态置「已上传」
 * @param sampleCode 采样编码
 * @param fileName   报告文件名（目录下仅一个 PDF 时可省略）
 */
export const confirmUploadReport = (sampleCode, fileName) =>
  post(`/api/reportpush/manage/orders/${encodeURIComponent(sampleCode)}/upload`, { sampleCode, fileName })

/**
 * 推送报告到医院接口（失败可重推）
 */
export const pushReport = (sampleCode) =>
  post(`/api/reportpush/manage/orders/${encodeURIComponent(sampleCode)}/push`)

/**
 * 删除报告（记录 + RustFS 对象）
 */
export const deletePushRecord = (sampleCode) =>
  del(`/api/reportpush/manage/orders/${encodeURIComponent(sampleCode)}`)

/**
 * 扫描报告文件并重建索引（采样编码+姓名双重校验的匹配基础）
 */
export const scanReportFiles = () => post('/api/reportpush/manage/scan')

/**
 * 报告文件索引状态（是否已扫描、文件数、根目录）
 */
export const fetchIndexStatus = () => get('/api/reportpush/manage/index/status')

/**
 * 一键批量上传并推送：勾选的订单智能匹配报告 → 上传 RustFS → 推送给医院
 * @param sampleCodes 采样编码数组（1~100 条）
 */
export const batchUploadPush = (sampleCodes) =>
  post('/api/reportpush/manage/orders/batch/upload-push', { sampleCodes })

// ==================== ReportPush 报告推送：机构绑定（超管） ====================

/**
 * 销售用户↔机构绑定列表
 */
export const fetchOrgBindings = () => get('/api/reportpush/manage/org-bindings')

/**
 * 新增绑定
 */
export const addOrgBinding = (payload) => post('/api/reportpush/manage/org-bindings', payload)

/**
 * 删除绑定
 */
export const removeOrgBinding = (userId, agentName) =>
  del('/api/reportpush/manage/org-bindings', { params: { userId, agentName } })

// ==================== ReportPush 报告推送：机构-医院编号映射（超管） ====================

/**
 * 医院编号映射列表
 */
export const fetchHospitals = () => get('/api/reportpush/manage/hospitals')

/**
 * 新增医院编号映射
 */
export const addHospital = (payload) => post('/api/reportpush/manage/hospitals', payload)

/**
 * 更新医院编号映射
 */
export const updateHospital = (payload) => put('/api/reportpush/manage/hospitals', payload)

/**
 * 删除医院编号映射
 */
export const removeHospital = (id) => del(`/api/reportpush/manage/hospitals/${id}`)
