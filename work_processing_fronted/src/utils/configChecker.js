// 生产环境配置检查工具
import config from '../config/index.js'

/**
 * 检查生产环境配置是否完整
 */
export function checkProductionConfig() {
  const errors = []
  const warnings = []
  
  // 检查必需的配置项
  if (!config.API_BASE_URL) {
    errors.push('API_BASE_URL 未配置')
  } else if (config.IS_PRODUCTION && config.API_BASE_URL.includes('your-production-server.com')) {
    errors.push('生产环境 API_BASE_URL 未修改，仍为默认值')
  }
  
  if (!config.WEBSOCKET_URL) {
    errors.push('WEBSOCKET_URL 未配置')
  } else if (config.IS_PRODUCTION && config.WEBSOCKET_URL.includes('your-production-server.com')) {
    errors.push('生产环境 WEBSOCKET_URL 未修改，仍为默认值')
  }
  
  // 检查生产环境特定配置
  if (config.IS_PRODUCTION) {
    if (config.ENABLE_DEV_TOOLS) {
      warnings.push('生产环境不建议启用开发工具')
    }
    
    if (config.DEBUG) {
      warnings.push('生产环境不建议启用调试模式')
    }
    
    if (config.ENABLE_CONSOLE_LOG) {
      warnings.push('生产环境不建议启用控制台日志')
    }
  }
  
  // 检查 HTTPS 配置
  if (config.IS_PRODUCTION) {
    if (!config.API_BASE_URL.startsWith('https://')) {
      warnings.push('生产环境建议使用 HTTPS 协议')
    }
    
    if (!config.WEBSOCKET_URL.startsWith('wss://')) {
      warnings.push('生产环境 WebSocket 建议使用 WSS 协议')
    }
  }
  
  return {
    isValid: errors.length === 0,
    errors,
    warnings,
    summary: {
      environment: config.IS_PRODUCTION ? '生产环境' : '开发环境',
      apiUrl: config.API_BASE_URL,
      websocketUrl: config.WEBSOCKET_URL,
      debugMode: config.DEBUG,
      devTools: config.ENABLE_DEV_TOOLS,
    }
  }
}

/**
 * 在控制台输出配置检查结果
 */
export function logConfigCheck() {
  const result = checkProductionConfig()
  
  console.log('\n=== 配置检查结果 ===')
  console.log('环境:', result.summary.environment)
  console.log('API地址:', result.summary.apiUrl)
  console.log('WebSocket地址:', result.summary.websocketUrl)
  
  if (result.errors.length > 0) {
    console.error('\n❌ 配置错误:')
    result.errors.forEach(error => console.error(`  - ${error}`))
  }
  
  if (result.warnings.length > 0) {
    console.warn('\n⚠️  配置警告:')
    result.warnings.forEach(warning => console.warn(`  - ${warning}`))
  }
  
  if (result.isValid && result.warnings.length === 0) {
    console.log('\n✅ 配置检查通过')
  }
  
  console.log('===================\n')
  
  return result
}

/**
 * 在生产环境启动时自动检查配置
 */
if (config.IS_PRODUCTION) {
  // 延迟执行，避免阻塞应用启动
  setTimeout(() => {
    logConfigCheck()
  }, 1000)
}
