import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './style/global.css'
import App from './App.vue'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import config, { getAppTitle } from './config/index.js'
import './utils/configChecker.js'
import { createPinia } from 'pinia'
import router from './router/index.js'
import { initErrorTracking } from './utils/errorTracking.js'
import { initWebVitals } from './utils/webVitals.js'
import { watch } from 'vue'
import { useAuthStore } from './store/authStore.js'

const app = createApp(App)
app.use(ElementPlus, {
  locale: zhCn,
})
app.use(createPinia())
app.use(router)

// 设置页面标题
document.title = getAppTitle()

// 在开发环境输出配置信息
if (config.IS_DEVELOPMENT && config.ENABLE_CONSOLE_LOG) {
  console.log('🚀 应用启动:', {
    environment: config.IS_DEVELOPMENT ? '开发环境' : '生产环境',
    version: config.APP_VERSION,
    buildTime: config.BUILD_TIME
  })
}

// 初始化全局错误跟踪
// 传入 app 让 Sentry 能够集成 Vue 生命周期
initErrorTracking(app)

// 初始化 Web Vitals (RUM) 上报 - 延迟到用户登录后再初始化，避免未认证时上报触发 401
try {
  const auth = useAuthStore()
  // 如果已经登录，立即初始化
  if (auth.isAuthenticated) {
    initWebVitals()
  } else {
    // 监听登录状态，登录后初始化一次
    watch(() => auth.isAuthenticated, (isAuth) => {
      if (isAuth) {
        initWebVitals()
      }
    })
  }
} catch (e) {
  // 如果在初始化时出现错误（极端情况），记录但不阻塞应用启动
  console.warn('初始化 RUM 时发生错误：', e)
}

app.mount('#app')
