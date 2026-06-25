import { defineStore } from 'pinia'
import { ElMessage } from 'element-plus'
import { login, refreshToken, getProfile, getMyMenus, logout as apiLogout } from '../api/authApi.js'

// 把后端的菜单树转换为前端路由 meta 信息
function flattenPermissions(tree = []) {
  const codes = new Set()
  const dfs = (nodes) => {
    nodes.forEach((n) => {
      if (n.code) {
        codes.add(n.code)
      }
      if (Array.isArray(n.children) && n.children.length > 0) {
        dfs(n.children)
      }
    })
  }
  dfs(tree)
  return Array.from(codes)
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null,
    menus: [],
    permissions: [],
    accessToken: localStorage.getItem('access_token') || '',
    refreshToken: localStorage.getItem('refresh_token') || '',
    tokenExpiresIn: Number(localStorage.getItem('token_expires_in') || 0),
    refreshExpiresIn: Number(localStorage.getItem('refresh_expires_in') || 0),
    loading: false,
    initialized: false,
    routesRegistered: false,
  }),
  getters: {
    isAuthenticated: (state) => !!state.accessToken,
    hasPermission: (state) => (code) => {
      if (!code) return true
      return state.permissions.includes(code)
    },
  },
  actions: {
    setAuthData(payload) {
      this.accessToken = payload.token
      this.refreshToken = payload.refreshToken
      this.tokenExpiresIn = payload.expiresIn
      this.refreshExpiresIn = payload.refreshExpiresIn
      this.user = payload.user
      this.menus = payload.menus || []
      this.permissions = payload.permissions || flattenPermissions(payload.menus || [])

      localStorage.setItem('access_token', this.accessToken)
      localStorage.setItem('refresh_token', this.refreshToken)
      localStorage.setItem('token_expires_in', String(this.tokenExpiresIn))
      localStorage.setItem('refresh_expires_in', String(this.refreshExpiresIn))
    },

    async login(form) {
      this.loading = true
      try {
        const data = await login(form)
        if (data.code !== 200) {
          throw new Error(data.msg || '登录失败')
        }
        this.setAuthData(data.data)
        ElMessage.success('登录成功')
        // do not mark initialized here — let router.beforeEach load profile/menus
        return true
      } catch (e) {
        console.error('登录失败', e)
        ElMessage.error(e.message || '登录失败，请稍后重试')
        return false
      } finally {
        this.loading = false
      }
    },

    async loadProfileAndMenus() {
      this.loading = true
      try {
        const [meRes, menuRes] = await Promise.all([getProfile(), getMyMenus()])
        if (meRes && meRes.code === 200) {
          this.user = meRes.data
        }
        if (menuRes && menuRes.code === 200) {
          this.menus = menuRes.data || []
          this.permissions = flattenPermissions(this.menus)
        }
        this.initialized = true
      } catch (e) {
        console.error('加载用户信息失败', e)
        this.clearAuth()
        throw e
      } finally {
        this.loading = false
      }
    },

    clearAuth() {
      this.user = null
      this.menus = []
      this.permissions = []
      this.accessToken = ''
      this.refreshToken = ''
      this.tokenExpiresIn = 0
      this.refreshExpiresIn = 0
      this.initialized = false
      localStorage.removeItem('access_token')
      localStorage.removeItem('refresh_token')
      localStorage.removeItem('token_expires_in')
      localStorage.removeItem('refresh_expires_in')
    },

    async logout() {
      try {
        await apiLogout()
      } catch {
        // ignore
      }
      this.clearAuth()
      ElMessage.success('已退出登录')
    },
  },
})


