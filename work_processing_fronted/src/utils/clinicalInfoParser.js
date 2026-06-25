// 临床信息解析工具

/**
 * 解析临床信息数据，将结构化数据转换为用户友好的显示格式
 * @param {string} clinicalInfoData - 结构化的临床信息数据（JSON字符串）
 * @returns {Object} 解析后的临床信息对象
 */
export function parseClinicalInfoData(clinicalInfoData) {
  if (!clinicalInfoData) return {}
  
  try {
    const data = typeof clinicalInfoData === 'string' ? JSON.parse(clinicalInfoData) : clinicalInfoData
    return data
  } catch (error) {
    return {}
  }
}

/**
 * 解析原始临床信息，提取关键信息
 * @param {string} clinicalInfo - 原始临床信息（JSON字符串）
 * @returns {Object} 解析后的关键信息
 */
export function parseClinicalInfo(clinicalInfo) {
  if (!clinicalInfo) return {}
  
  try {
    const data = typeof clinicalInfo === 'string' ? JSON.parse(clinicalInfo) : clinicalInfo
    
    const result = {}
    
    // 遍历临床信息数组，提取关键字段
    if (Array.isArray(data)) {
      data.forEach(item => {
        if (item.title && item.selectOptionList) {
          // 处理单选选项
          if (item.selectOptionList.length > 0) {
            result[item.title] = item.selectOptionList.map(option => option.name).join(', ')
          }
        } else if (item.title && item.content !== undefined) {
          // 处理输入框内容
          result[item.title] = item.content
        } else if (item.title && item.imageList) {
          // 处理图片上传
          result[item.title] = `${item.imageList.length}张图片`
        }
      })
    }
    
    return result
  } catch (error) {
    return {}
  }
}

/**
 * 获取性别显示文本
 * @param {number} sex - 性别代码（1-男，2-女）
 * @returns {string} 性别显示文本
 */
export function getSexText(sex) {
  switch (sex) {
    case 1: return '男'
    case 2: return '女'
    default: return '未知'
  }
}

/**
 * 获取订单状态显示文本
 * @param {number} status - 状态代码
 * @returns {string} 状态显示文本
 */
export function getStatusText(status) {
  switch (status) {
    case 1: return '已通过'
    case 2: return '停止检测'
    case 3: return '服务完成'
    default: return '未知状态'
  }
}

/**
 * 获取订单状态对应的标签类型（用于 Element Plus 的 el-tag）
 * @param {number} status - 状态代码
 * @returns {string} 标签类型
 */
export function getStatusTagType(status) {
  switch (status) {
    case 1: return 'success'
    case 2: return 'danger'
    case 3: return 'info'
    default: return 'warning'
  }
}

/**
 * 格式化临床信息用于卡片显示
 * @param {Object} parsedInfo - 解析后的临床信息
 * @param {number} maxItems - 最多显示的条目数
 * @returns {Array} 格式化后的信息数组
 */
export function formatClinicalInfoForCard(parsedInfo, maxItems = 3) {
  const items = []
  const entries = Object.entries(parsedInfo)
  
  for (let i = 0; i < Math.min(entries.length, maxItems); i++) {
    const [key, value] = entries[i]
    if (value && value.toString().trim()) {
      items.push({
        label: key,
        value: value.toString().substring(0, 30) + (value.toString().length > 30 ? '...' : '')
      })
    }
  }
  
  return items
}
