// 配置管理系统
// 支持开发环境和生产环境的配置分离

/**
 * 环境检测
 */
const isDevelopment = import.meta.env.MODE === 'development'
const isProduction = import.meta.env.MODE === 'production'


// /**
//  * 开发环境配置
//  */
// const developmentConfig = {
//   // API 配置
//   API_BASE_URL: 'https://www.fmtsw-lsy.top',
  
//   // WebSocket 配置
//   WEBSOCKET_URL: 'https://www.fmtsw-lsy.top/ws',
  
//   // 应用配置
//   APP_TITLE: '富玛特-先声合作订单系统 - 开发环境',
//   APP_VERSION: '1.0.0',
  
//   // 开发工具
//   ENABLE_DEV_TOOLS: true,
//   ENABLE_CONSOLE_LOG: true,
  
//   // 调试配置
//   DEBUG: true,
//   MOCK_DATA: false,
// }

// /**
//  * 生产环境配置
//  * 请根据实际生产服务器地址修改相关URL
//  */
// const productionConfig = {
//   // API 配置 - 请修改为实际生产服务器地址
//   API_BASE_URL: 'https://www.fmtsw-lsy.top',
  
//   // WebSocket 配置 - 请修改为实际生产服务器地址
//   WEBSOCKET_URL: 'https://www.fmtsw-lsy.top/ws',
  
//   // 应用配置
//   APP_TITLE: '富玛特-先声合作订单系统',
//   APP_VERSION: '1.0.0',
  
//   // 开发工具
//   ENABLE_DEV_TOOLS: false,
//   ENABLE_CONSOLE_LOG: false,
  
//   // 调试配置
//   DEBUG: false,
//   MOCK_DATA: false,
//   // Sentry 配置（如使用 Sentry，请在生产环境填入 DSN）
//   SENTRY_DSN: import.meta.env.VITE_SENTRY_DSN || '',
// }

/**
 * 通用配置
 */
const commonConfig = {
  // 应用信息
  APP_NAME: 'work_processing_front',
  BUILD_TIME: new Date().toISOString(),
  
  // 通知配置
  NOTIFICATION_MAX_COUNT: 50,
  NOTIFICATION_CLEANUP_DAYS: 30,
  
  // WebSocket 重连配置
  WS_RECONNECT_ATTEMPTS: 5,
  WS_RECONNECT_DELAY: 3000,
  
  // API 请求配置
  API_TIMEOUT: 10000,
  API_RETRY_ATTEMPTS: 3,
}

/**
 * 根据环境选择配置
 */
const envConfig = isProduction ? productionConfig : developmentConfig

/**
 * 合并配置
 */
const config = {
  ...commonConfig,
  ...envConfig,
  
  // 环境标识
  NODE_ENV: import.meta.env.MODE,
  IS_DEVELOPMENT: isDevelopment,
  IS_PRODUCTION: isProduction,
}
const config = {
  // 从当前的 .env 文件中动态读取
  API_BASE_URL: import.meta.env.VITE_API_BASE_URL,
  WEBSOCKET_URL: import.meta.env.VITE_WEBSOCKET_URL,
  APP_TITLE: import.meta.env.VITE_APP_TITLE,
  
  // 依旧保留通用配置
  APP_NAME: 'work_processing_front',
  BUILD_TIME: new Date().toISOString(),
  API_TIMEOUT: 10000,
  
  IS_DEVELOPMENT: isDevelopment,
  IS_PRODUCTION: isProduction,
}

/**
 * 配置验证
 */
function validateConfig() {
  const requiredFields = ['API_BASE_URL', 'WEBSOCKET_URL', 'APP_TITLE']
  
  for (const field of requiredFields) {
    if (!config[field]) {
      console.error(`配置验证失败：缺少必需字段 ${field}`)
      return false
    }
  }
  
  // 检查生产环境URL是否已修改
  if (isProduction) {
    if (config.API_BASE_URL.includes('your-production-server.com')) {
      console.warn('警告：生产环境API地址未配置，请在 src/config/index.js 中修改')
    }
    if (config.WEBSOCKET_URL.includes('your-production-server.com')) {
      console.warn('警告：生产环境WebSocket地址未配置，请在 src/config/index.js 中修改')
    }
  }
  
  return true
}

// 运行配置验证
validateConfig()

// 开发环境下输出配置信息
if (isDevelopment && config.ENABLE_CONSOLE_LOG) {
  console.log('当前环境配置：', config)
}

export default config

/**
 * 获取API基础URL
 */
export const getApiBaseUrl = () => config.API_BASE_URL

/**
 * 获取API URL（别名）
 */
export const getApiUrl = () => config.API_BASE_URL

/**
 * 获取WebSocket URL
 */
export const getWebSocketUrl = () => config.WEBSOCKET_URL

/**
 * 检查是否为开发环境
 */
export const isDev = () => config.IS_DEVELOPMENT

/**
 * 检查是否为生产环境
 */
export const isProd = () => config.IS_PRODUCTION

/**
 * 获取应用标题
 */
export const getAppTitle = () => config.APP_TITLE

/**
 * 检查是否启用调试
 */
export const isDebugEnabled = () => config.DEBUG

/**
 * 检查是否启用控制台日志
 */
export const isConsoleLogEnabled = () => config.ENABLE_CONSOLE_LOG
