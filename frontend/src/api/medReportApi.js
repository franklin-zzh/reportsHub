import { get, post, put, del } from './httpClient.js'

// ==================== MedReportSync 管理端：报告 ====================

/**
 * 分页查询报告（hospitalId 必填；serviceBillId/startTime/endTime 可选）
 */
export const fetchReports = (params) => get('/api/medreportsync/manage/reports', { params })

/**
 * 上传报告（multipart：hospitalId、serviceBillId、file）
 */
export const uploadReport = (hospitalId, serviceBillId, file) => {
  const form = new FormData()
  form.append('hospitalId', hospitalId)
  form.append('serviceBillId', serviceBillId)
  form.append('file', file)
  return post('/api/medreportsync/manage/reports', form)
}

/**
 * 更新报告（multipart：file，替换该记录对应 PDF）
 */
export const updateReport = (id, file) => {
  const form = new FormData()
  form.append('file', file)
  return put(`/api/medreportsync/manage/reports/${id}`, form)
}

/**
 * 删除报告
 */
export const deleteReport = (id) => del(`/api/medreportsync/manage/reports/${id}`)

// ==================== MedReportSync 管理端：医院 ====================

/**
 * 医院配置列表
 */
export const fetchHospitals = () => get('/api/medreportsync/manage/hospitals')

/**
 * 新增医院
 */
export const createHospital = (payload) => post('/api/medreportsync/manage/hospitals', payload)

/**
 * 更新医院
 */
export const updateHospital = (payload) => put('/api/medreportsync/manage/hospitals', payload)

/**
 * 删除医院
 */
export const deleteHospital = (id) => del(`/api/medreportsync/manage/hospitals/${id}`)
