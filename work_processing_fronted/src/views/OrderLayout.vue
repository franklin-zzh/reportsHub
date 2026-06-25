<template>
  <div class="app-shell">
    <el-container class="app-container">
      <!-- 桌面端侧边栏 -->
      <el-aside width="230px" class="sidebar desktop-sidebar">
        <div class="brand">
          <div class="brand-info">
            <strong>富玛特-先声合作订单系统</strong>
          </div>
        </div>
        <el-scrollbar class="menu-scroll">
          <div
            v-for="group in sideMenus"
            :key="group.title"
            class="menu-group"
          >
            <div class="menu-group-title">{{ group.title }}</div>
            <el-menu
              :default-active="activePath"
              router
              class="menu"
              :collapse="false"
            >
              <el-menu-item
                v-for="item in group.items"
                :key="item.path"
                :index="item.path"
                :disabled="!auth.hasPermission(item.permission)"
              >
                <el-icon v-if="item.icon">
                  <component :is="item.icon" />
                </el-icon>
                <span>{{ item.title }}</span>
              </el-menu-item>
            </el-menu>
          </div>
        </el-scrollbar>
        <div class="sidebar-footer" />
      </el-aside>

      <!-- 移动端抽屉菜单 -->
      <el-drawer
        v-model="mobileMenuVisible"
        :with-header="false"
        direction="ltr"
        size="280px"
        class="mobile-drawer"
        :modal="true"
        :close-on-click-modal="true"
      >
        <div class="mobile-sidebar">
          <div class="brand">
            <div class="brand-info">
              <strong>富玛特-先声合作订单系统</strong>
            </div>
          </div>
          <el-scrollbar class="menu-scroll">
            <div
              v-for="group in sideMenus"
              :key="group.title"
              class="menu-group"
            >
              <div class="menu-group-title">{{ group.title }}</div>
              <el-menu
                :default-active="activePath"
                router
                class="menu"
                :collapse="false"
                @select="handleMenuSelect"
              >
                <el-menu-item
                  v-for="item in group.items"
                  :key="item.path"
                  :index="item.path"
                  :disabled="!auth.hasPermission(item.permission)"
                >
                  <el-icon v-if="item.icon">
                    <component :is="item.icon" />
                  </el-icon>
                  <span>{{ item.title }}</span>
                </el-menu-item>
              </el-menu>
            </div>
          </el-scrollbar>
        </div>
      </el-drawer>

      <el-container class="main-wrapper">
        <el-header class="topbar">
          <div class="topbar-left">
            <!-- 移动端菜单按钮 -->
            <el-button
              class="mobile-menu-btn"
              :icon="MenuIcon"
              text
              @click="mobileMenuVisible = true"
            />
            <div class="topbar-title-group">
              <div class="page-title">
                {{ currentTitle }}
              </div>
              <div class="breadcrumb hidden-mobile">
                <span>当前位置：</span>
                <em>{{ currentTitle }}</em>
              </div>
            </div>
          </div>
          <div class="topbar-right">
            <NotificationPanel class="topbar-notification" />
            <el-dropdown trigger="click" @command="handleUserCommand">
              <span class="topbar-user">
                <span class="avatar avatar-small">{{ userInitial }}</span>
                <span class="user-name hidden-mobile">
                  {{ auth.user?.displayName || auth.user?.username || '用户' }}
                </span>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </el-header>
        <el-main class="page-body">
          <div class="page-content">
            <div class="content-scroll">
              <router-view />
            </div>
          </div>
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Tickets, User, Setting, Lock, Menu as MenuIcon, Monitor as MonitorIcon, DataAnalysis } from '@element-plus/icons-vue'
import { useAuthStore } from '../store/authStore.js'
import NotificationPanel from '../components/NotificationPanel.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// 移动端菜单抽屉控制
const mobileMenuVisible = ref(false)

// 移动端选择菜单后关闭抽屉
const handleMenuSelect = () => {
  mobileMenuVisible.value = false
}

// 图标映射
const iconMap = {
  'DataAnalysis': DataAnalysis,
  'Tickets': Tickets,
  'User': User,
  'Setting': Setting,
  'Lock': Lock,
  'Menu': MenuIcon,
  'Monitor': MonitorIcon,
  'Avatar': User, // 角色管理使用User图标
}

// 将后端菜单数据转换为前端格式
function transformMenuData(menus = []) {
  return menus
    .filter(menu => menu.type === 'MENU' && !menu.hidden) // 只显示菜单类型且未隐藏的
    .map(menu => ({
      title: menu.name,
      // 支持后端返回 snake_case 或 camelCase 字段名
      path: menu.routePath || menu.route_path || null,
      icon: menu.icon ? iconMap[menu.icon] : null,
      permission: menu.code,
      // children 保持原始结构以便递归处理
      children: menu.children ? transformMenuData(menu.children) : []
    }))
}

// 构建菜单组结构
function buildMenuGroups(menus = []) {
  const groups = []

  menus.forEach(menu => {
    // 根级菜单节点（有子菜单的节点）
    if (menu.children && menu.children.length > 0) {
      const group = {
        title: menu.title,
        items: menu.children
      }
      groups.push(group)
    }
    // 单个菜单项（没有子菜单但有路径的节点）
    else if (menu.path) {
      // 将单个菜单项归类到"业务中心"组
      let group = groups.find(g => g.title === '业务中心')
      if (!group) {
        group = { title: '业务中心', items: [] }
        groups.unshift(group) // 业务中心放在第一位
      }
      group.items.push(menu)
    }
  })

  return groups
}

const activePath = computed(() => route.path)

const sideMenus = computed(() => {
  // 使用后端动态菜单数据
  const transformedMenus = transformMenuData(auth.menus)

  return buildMenuGroups(transformedMenus)
    .map(group => ({
      title: group.title,
      items: group.items.filter(item => auth.hasPermission(item.permission)),
    }))
    .filter(group => group.items.length > 0)
})

const currentTitle = computed(() => route.meta.title || '仪表盘')

const userInitial = computed(() => {
  const name = auth.user?.displayName || auth.user?.username || ''
  return name ? name[0].toUpperCase() : 'U'
})

const handleLogout = async () => {
  await auth.logout()
  router.replace('/login')
}

const handleUserCommand = async (cmd) => {
  if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'logout') {
    await handleLogout()
  }
}
</script>

<style scoped>
.app-shell {
  height: 100vh;
  background: #f3f6fb;
  display: flex;
  overflow: hidden;
}

.app-container {
  width: 100%;
  height: 100%;
}

/* 桌面端侧边栏 */
.sidebar {
  background: #0f1629;
  color: #e6ebff;
  display: flex;
  flex-direction: column;
  padding: 16px 12px;
}

/* 移动端侧边栏（抽屉内） */
.mobile-sidebar {
  background: #0f1629;
  color: #e6ebff;
  display: flex;
  flex-direction: column;
  padding: 16px 12px;
  height: 100%;
}

.mobile-drawer :deep(.el-drawer__body) {
  padding: 0;
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 20px;
}

.brand-info small {
  color: #94a3b8;
  font-size: 12px;
}

.brand-info {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
  align-items: center;
  text-align: center;
}

.brand-info strong {
  white-space: nowrap;
  display: block;
  font-size: 15px;
  letter-spacing: 0.5px;
  font-weight: 600;
  text-overflow: ellipsis;
  overflow: hidden;
  color: #e5edff;
}

.menu-scroll {
  flex: 1;
}

.menu-group {
  margin-bottom: 12px;
}

.menu-group-title {
  font-size: 13px;
  color: #8b98b8;
  text-transform: uppercase;
  letter-spacing: 1px;
  margin: 8px 0;
}

.menu {
  border-right: none;
  background: transparent;
}

.menu :deep(.el-menu-item) {
  border-radius: 8px;
  margin: 4px 0;
  color: #d2d8f2;
}

.menu :deep(.el-menu-item.is-active) {
  background: rgba(64, 158, 255, 0.15);
  color: #fff;
}

.menu :deep(.el-menu-item .el-icon) {
  font-size: 18px;
  margin-right: 8px;
}

.sidebar-footer {
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  padding-top: 12px;
  margin-top: 12px;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: rgba(148, 163, 184, 0.3);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
}

.topbar-user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.topbar-user .user-name {
  color: #4b5563;
  font-size: 14px;
}

.main-wrapper {
  background: #f3f6fb;
}

.topbar {
  height: 72px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid #e4e9f2;
  position: relative;
  z-index: 100;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.mobile-menu-btn {
  display: none;
  font-size: 20px;
  padding: 8px;
}

.topbar-title-group {
  flex: 1;
  min-width: 0;
}

.topbar-title-group .page-title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.topbar-notification {
  display: flex;
  align-items: center;
}

.page-title {
  font-size: 18px;
  font-weight: 600;
  color: #1f2937;
}

.breadcrumb {
  font-size: 13px;
  color: #94a3b8;
}

.breadcrumb em {
  font-style: normal;
  color: #3b82f6;
}

.page-body {
  padding: 0;
}

.page-content {
  padding: 24px;
  height: calc(100vh - 72px);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.page-content :deep(.content-scroll) {
  flex: 1;
  min-height: 0;
  background: #fff;
  border-radius: 14px;
  padding: 16px;
  overflow: auto;
  box-shadow: 0 6px 16px rgba(15, 23, 42, 0.08);
}

/* 移动端隐藏类 */
.hidden-mobile {
  display: block;
}

/* 响应式设计 */
@media (max-width: 768px) {
  /* 隐藏桌面端侧边栏 */
  .desktop-sidebar {
    display: none !important;
  }

  /* 显示移动端菜单按钮 */
  .mobile-menu-btn {
    display: inline-flex !important;
  }

  /* 隐藏移动端不需要的元素 */
  .hidden-mobile {
    display: none !important;
  }

  /* 移动端顶部栏优化 */
  .topbar {
    height: 56px;
    padding: 0 12px;
  }

  .topbar-left {
    gap: 8px;
  }

  .page-title {
    font-size: 16px;
  }

  .topbar-right {
    gap: 8px;
  }

  .topbar-user .user-name {
    display: none;
  }

  /* 移动端页面内容优化 */
  .page-content {
    padding: 12px;
    height: calc(100vh - 56px);
  }

  .page-content :deep(.content-scroll) {
    border-radius: 8px;
    padding: 12px;
  }

  /* 移动端品牌标题优化 */
  .brand-info strong {
    font-size: 14px;
  }
}

/* 小屏幕手机优化 */
@media (max-width: 480px) {
  .topbar {
    padding: 0 8px;
  }

  .page-content {
    padding: 8px;
  }

  .page-content :deep(.content-scroll) {
    padding: 8px;
  }

  .page-title {
    font-size: 14px;
  }
}

/* 触摸优化 */
@media (hover: none) and (pointer: coarse) {
  .menu :deep(.el-menu-item) {
    min-height: 44px;
    padding: 12px 16px;
  }

  .topbar-user {
    padding: 8px;
    min-height: 44px;
  }

  .mobile-menu-btn {
    min-width: 44px;
    min-height: 44px;
  }
}
</style>
