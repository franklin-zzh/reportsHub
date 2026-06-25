import * as Sentry from '@sentry/vue'
import { BrowserTracing } from '@sentry/tracing'
import config from '../config/index.js'

export function initErrorTracking(app) {
  if (typeof window === 'undefined') return

  // 初始化 Sentry（仅在生产环境并且配置了 DSN 时）
  try {
    const dsn = config.SENTRY_DSN || import.meta.env.VITE_SENTRY_DSN
    if (dsn) {
      Sentry.init({
        app,
        dsn,
        integrations: [new BrowserTracing()],
        tracesSampleRate: 0.05, // 采样率，可根据需要调整
        environment: import.meta.env.MODE,
      })
    }
  } catch (e) {
    console.error('初始化 Sentry 失败', e)
  }

  // 保留浏览器层面的全局捕获作为兜底
  window.addEventListener('error', (event) => {
    try {
      // 若 Sentry 已初始化，会自动捕获；这里用于本地打印
      console.error('[Global error]', event.error || event.message)
    } catch (e) {
    }
  })

  window.addEventListener('unhandledrejection', (event) => {
    try {
      console.error('[Unhandled rejection]', event.reason)
    } catch (e) {
    }
  })
}


