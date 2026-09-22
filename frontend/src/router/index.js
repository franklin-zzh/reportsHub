import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '../store/authStore.js'

const LoginPage = () => import('../views/LoginPage.vue')
const OrderLayout = () => import('../views/OrderLayout.vue')
const ForbiddenPage = () => import('../views/ForbiddenPage.vue')

export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: LoginPage,
    meta: { public: true, title: '登录' },
  },
  {
    path: '/forbidden',
    name: 'Forbidden',
    component: ForbiddenPage,
    meta: { public: true, title: '无权限' },
  },
]

export const asyncRoutes = [
  {
    path: '/',
    name: 'OrderLayout',
    component: OrderLayout,
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'OrderRoot',
        redirect: '/orders', // 默认重定向到订单页面
      },
      {
        path: 'reporthub',
        name: 'ReportHub',
        component: () => import('../views/reporthub/ReportHubPage.vue'),
        meta: { title: '报告分发中台', requiresAuth: true }
      },
    ],
  },
]

const router = createRouter({
  history: createWebHashHistory(),
  routes: [...constantRoutes, ...asyncRoutes],
})

// 动态注册路由
function registerDynamicRoutes(menus = []) {
  const routes = []
  let firstAccessibleRoute = null
  console.log('[router] registerDynamicRoutes called, menus length=', Array.isArray(menus) ? menus.length : 0)

  function processMenus(menuItems) {
    menuItems.forEach(menu => {
      const routePath = menu.routePath || menu.route_path
      if (menu.type === 'MENU' && routePath && menu.component) {
        // 使用 import.meta.glob 预生成可用组件映射，避免动态 import 的变量限制
        const viewModules = import.meta.glob('../views/**/*.vue')
        const compRaw = String(menu.component || '')
        // 规范化组件路径：去掉前缀 views/ 或 /views/
        const compNormalized = compRaw.replace(/^\/?views\//, '')
        // 可能后端只提供文件名（OrderListPage），或带子目录（orders/OrderListPage）
        const candidateSuffixes = [
          `/${compNormalized}.vue`,
          `/${compRaw}.vue`,
          `/${compRaw.replace(/^\/+/, '')}.vue`,
        ]
        let matchKey = Object.keys(viewModules).find(k =>
          candidateSuffixes.some(suf => k.endsWith(suf))
        )
        if (!matchKey) {
          // 还尝试直接匹配末尾文件名（不包含路径）
          const fileName = compNormalized.split('/').pop()
          matchKey = Object.keys(viewModules).find(k => k.endsWith(`/${fileName}.vue`))
        }
        if (!matchKey) {
          console.warn(`[router] 无法找到前端组件文件匹配: ${menu.component} (routePath=${routePath})`)
          return
        }
        console.log(`[router] component match for ${menu.component} => ${matchKey}`)
        const component = viewModules[matchKey]

        const route = {
          path: routePath,
          name: String(routePath).replace(/^\//, '').replace(/\//g, '_').replace(/^-/, ''),
          component: component,
          meta: {
            title: menu.name,
            permission: menu.code,
          },
        }

        routes.push(route)
        console.log('[router] add dynamic route', route.path, 'name=', route.name)

        // 记录第一个可访问的路由作为默认重定向
        if (!firstAccessibleRoute && routePath !== '/profile') {
          firstAccessibleRoute = routePath
        }
      }

      // 递归处理子菜单
      if (menu.children && menu.children.length > 0) {
        processMenus(menu.children)
      }
    })
  }

  processMenus(menus)

  // 将动态路由添加到OrderLayout的子路由中
  const orderLayoutRoute = asyncRoutes.find(route => route.path === '/')
  if (orderLayoutRoute) {
    // 更新默认重定向到第一个可访问的路由（替换空路径的重定向）
    if (firstAccessibleRoute && orderLayoutRoute.children && orderLayoutRoute.children.length > 0) {
      const redirectChild = orderLayoutRoute.children.find(c => c.path === '')
      if (redirectChild) {
        redirectChild.redirect = firstAccessibleRoute
      }
    }

    // 将每个动态路由作为子路由添加到 OrderLayout（使用路由名）
    routes.forEach(r => {
      router.addRoute(orderLayoutRoute.name, r)
    })
  }
}

router.beforeEach(async (to, from, next) => {
  const auth = useAuthStore()

  if (to.meta.public) {
    return next()
  }

  if (!auth.isAuthenticated) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }

  // 首次进入时拉取用户信息和菜单
  if (!auth.initialized) {
    console.log('[router] beforeEach: loading profile and menus')
    try {
      // 加上超时保护，避免 auth.loadProfileAndMenus 长时间挂起导致路由永远未继续
      const timeoutMs = 5000
      await Promise.race([
        (async () => { await auth.loadProfileAndMenus(); return true })(),
        new Promise((_, reject) => setTimeout(() => reject(new Error('auth.loadProfileAndMenus timeout')), timeoutMs))
      ])
      console.log('[router] menus after load:', auth.menus && auth.menus.length)

      // 动态注册路由（保护执行）
      try {
        if (auth.menus && auth.menus.length > 0) {
          registerDynamicRoutes(auth.menus)
        }
      } catch (regErr) {
        console.error('[router] registerDynamicRoutes failed', regErr)
      }

      // 如果当前目标路由在注册前未命中，重新导航一次以触发新的路由匹配
      if (to.matched.length === 0) {
        return next({ path: to.fullPath, replace: true })
      }
    } catch (err) {
      // 如果是未授权（例如旧 token/跨环境缓存导致），清除认证并跳转登录
      try {
        const status = err && err.response && err.response.status
        if (status === 401) {
          console.warn('[router] auth init returned 401 - clearing auth and redirecting to login')
          try { auth.clearAuth() } catch (e) { console.warn('clearAuth failed', e) }
          return next({ path: '/login', query: { redirect: to.fullPath } })
        }
      } catch (e) {
        console.error('[router] error checking auth init failure status', e)
      }

      // 其他错误：记录并继续路由以避免空白页面
      console.error('[router] auth initialization failed or timed out, proceeding routing to avoid blank page:', err)
      try { auth.initialized = true } catch (e) {}
      return next()
    }
  }

  const requiredPerm = to.meta.permission
  if (requiredPerm && !auth.hasPermission(requiredPerm)) {
    return next('/forbidden')
  }

  return next()
})

export default router


