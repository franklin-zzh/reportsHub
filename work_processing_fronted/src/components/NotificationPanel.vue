<template>
  <div class="notification-panel">
    <!-- 通知按钮 -->
    <el-badge 
      :value="displayCount" 
      :hidden="displayCount === 0" 
      :type="badgeType"
      :max="99"
      :class="[
        'notification-badge',
        { 'badge-bounce': badgeJustUpdated }
      ]"
    >
      <el-button 
        :type="hasUnread ? 'primary' : 'default'"
        :icon="Bell" 
        circle 
        @click="togglePanel"
        :class="{ 
          'notification-btn-active': hasUnread,
          'notification-btn-new': newCount > 0,
          'btn-shake': newCount > 0 && newNotificationReceived
        }"
        size="large"
      >
      </el-button>
    </el-badge>

    <!-- 通知面板 -->
    <el-drawer
      v-model="panelVisible"
      title="订单通知"
      :with-header="true"
      size="360px"
      direction="rtl"
      :modal="false"
      :append-to-body="true"
      :close-on-click-modal="false"
      custom-class="notification-drawer"
    >
      <!-- 工具栏 -->
      <div class="notification-toolbar">
        <div class="toolbar-left">
          <span class="connection-status">
            <el-icon :color="connectionStatusColor">
              <component :is="connectionStatusIcon" />
            </el-icon>
            {{ connectionStatusText }}
          </span>
          <div class="notification-stats">
            <el-tag v-if="newCount > 0" type="danger" size="small" round>
              {{ newCount }} 新通知
            </el-tag>
            <el-tag v-if="unreadCount > 0" type="warning" size="small" round>
              共 {{ unreadCount }} 未读
            </el-tag>
          </div>
        </div>
        <div class="toolbar-right">
          <el-button size="small" @click="markAllAsRead" :disabled="unreadCount === 0">
            全部已读
          </el-button>
          <el-button size="small" @click="clearAllNotifications" type="danger" plain>
            清空
          </el-button>
        </div>
      </div>

      <!-- 通知列表 -->
      <div class="notification-list">
        <div v-if="notifications.length === 0" class="empty-state">
          <el-empty description="暂无通知" />
        </div>
        
        <div v-else class="notification-items">
          <div 
            v-for="notification in notifications" 
            :key="notification.notificationId"
            :class="[
              'notification-item', 
              { 
                'unread': !notification.read,
                'is-new': notification.isNew && !notification.read
              }
            ]"
            @click="handleNotificationClick(notification)"
          >
            <!-- 通知图标 -->
            <div class="notification-icon">
              <el-icon :color="getNotificationIconColor(notification.type)" size="20">
                <component :is="getNotificationIcon(notification.type)" />
              </el-icon>
            </div>
            
            <!-- 通知内容 -->
            <div class="notification-content">
              <div class="notification-title">
                {{ notification.typeDescription }}订单通知
                <el-tag 
                  v-if="notification.isNew && !notification.read" 
                  type="danger" 
                  size="small" 
                  round
                  class="new-tag"
                >
                  新
                </el-tag>
                <el-tag 
                  v-else-if="!notification.read" 
                  type="warning" 
                  size="small" 
                  round
                  class="unread-tag"
                >
                  未读
                </el-tag>
                <el-tag 
                  v-else
                  type="info" 
                  size="small" 
                  round
                  class="read-tag"
                >
                  已读
                </el-tag>
              </div>
              <div class="notification-message">
                订单号：{{ notification.orderId }}
              </div>
              <div class="notification-time">
                {{ formatTime(notification.notificationTime) }}
              </div>
            </div>
            
            <!-- 操作按钮 -->
            <div class="notification-actions">
              <el-button 
                size="small" 
                type="text" 
                @click.stop="removeNotification(notification)"
                :icon="Close"
              />
            </div>
          </div>
        </div>
      </div>
      
      <!-- 底部操作 -->
      <template #footer>
        <div class="notification-footer">
          <el-button @click="reconnectWebSocket" v-if="!isConnected" type="primary">
            重新连接
          </el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { 
  Bell, 
  Connection, 
  Finished,
  Plus,
  Edit,
  Close,
  Warning
} from '@element-plus/icons-vue'
import websocketService from '../services/websocketService.js'

// 响应式数据
const panelVisible = ref(false)
const notifications = ref([])
const isConnected = ref(false)
const newNotificationCount = ref(0)
const badgeJustUpdated = ref(false)
const newNotificationReceived = ref(false)
let statusInterval = null

const handleVisibilityChange = () => {
  if (!document.hidden) {
    refreshNotifications()
  }
}

const ensureWebSocketConnected = async () => {
  try {
    await websocketService.connect()
    isConnected.value = true
  } catch (error) {
    console.error('WebSocket连接失败', error)
    isConnected.value = false
    ElMessage.warning('WebSocket连接失败，稍后将自动重试')
  }
}

// 计算属性
const unreadCount = computed(() => {
  return notifications.value.filter(n => !n.read).length
})

const newCount = computed(() => {
  return notifications.value.filter(n => n.isNew && !n.read).length
})

const displayCount = computed(() => {
  // 优先显示新通知数量，如果没有新通知则显示未读数量
  return newCount.value > 0 ? newCount.value : unreadCount.value
})

const badgeType = computed(() => {
  // 新通知用红色，普通未读用蓝色
  return newCount.value > 0 ? 'danger' : 'primary'
})

const hasUnread = computed(() => {
  return unreadCount.value > 0
})

const connectionStatusColor = computed(() => {
  return isConnected.value ? '#67C23A' : '#F56C6C'
})

const connectionStatusIcon = computed(() => {
  return isConnected.value ? Finished : Warning
})

const connectionStatusText = computed(() => {
  return isConnected.value ? '已连接' : '未连接'
})

// 方法
const togglePanel = async () => {
  panelVisible.value = !panelVisible.value
  if (panelVisible.value) {
    // 打开面板时刷新通知列表
    await refreshNotifications()
  }
}

const refreshNotifications = async () => {
  // 获取最新的通知数据
  const latestNotifications = websocketService.getNotifications()
  const latestConnected = websocketService.isConnected()
  const latestNewCount = websocketService.getNewCount()
  
  // 更新响应式数据
  notifications.value = [...latestNotifications] // 创建新数组引用，确保响应式更新
  isConnected.value = latestConnected
  newNotificationCount.value = latestNewCount
  
  // 使用 nextTick 确保 DOM 更新完成
  await nextTick()
  
  // 加载已读状态
  loadNotificationsState()
  
}

const handleNotificationClick = async (notification) => {
  // 使用 WebSocket 服务的方法标记为已读（会同步到服务器）
  await websocketService.markAsRead(notification.notificationId)
  
  // 刷新本地状态
  await refreshNotifications()
  
  // 发出全局事件，通知订单列表组件打开指定订单的详情
  window.dispatchEvent(new CustomEvent('openOrderDetail', {
    detail: {
      orderId: notification.orderId
    }
  }))
  
  ElMessage.success(`正在打开订单 ${notification.orderId} 详情页`)
}

const markAllAsRead = async () => {
  try {
    // 使用 WebSocket 服务的方法标记所有为已读（会同步到服务器）
    await websocketService.markAllAsRead()
    
    // 刷新本地状态
    await refreshNotifications()
    
    ElMessage.success('所有通知已标记为已读')
  } catch (error) {
    console.error('标记所有通知为已读失败:', error)
    ElMessage.warning('通知已从本地标记为已读，但服务器同步可能失败')
  }
}

const clearAllNotifications = async () => {
  try {
    await ElMessageBox.confirm(
      '确定要清空所有通知吗？此操作将同时清空服务器和本地的通知数据，不可恢复。',
      '确认清空',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
      }
    )
    
    // 显示加载提示
    const loading = ElMessage({
      message: '正在清空通知...',
      type: 'info',
      duration: 0 // 不自动关闭
    })
    
    try {
      const success = await websocketService.clearNotifications()
      loading.close()
      
      if (success) {
        notifications.value = []
        ElMessage.success('所有通知已清空')
      } else {
        ElMessage.warning('通知已从本地清空，但服务器同步可能失败')
        notifications.value = []
      }
    } catch (error) {
      loading.close()
      console.error('清空通知失败:', error)
      ElMessage.error('清空通知失败，请稍后重试')
    }
  } catch {
    // 用户取消
  }
}

const removeNotification = async (notification) => {
  try {
    // 显示加载状态（可选，对于单个删除操作可能太快）
    const success = await websocketService.removeNotification(notification.notificationId)
    
    if (success) {
      await refreshNotifications()
      ElMessage.success('通知已删除')
    } else {
      await refreshNotifications()
      ElMessage.warning('通知已从本地删除，但服务器同步可能失败')
    }
  } catch (error) {
    console.error('删除通知失败:', error)
    await refreshNotifications() // 刷新本地状态
    ElMessage.error('删除通知失败，请稍后重试')
  }
}

const reconnectWebSocket = async () => {
  try {
    await websocketService.connect()
    isConnected.value = true
    ElMessage.success('WebSocket重新连接成功')
  } catch (error) {
    isConnected.value = false
    ElMessage.error('WebSocket重新连接失败')
  }
}


// 注意：状态管理已移至 WebSocket 服务中，这里保留兼容性方法
const saveNotificationsState = () => {
  // 状态现在由 WebSocket 服务统一管理
}

const loadNotificationsState = () => {
  // 状态现在由 WebSocket 服务统一管理
}

const getNotificationIcon = (type) => {
  switch (type) {
    case 1: return Plus    // 新增订单
    case 2: return Edit    // 修改订单
    default: return Bell   // 默认
  }
}

const getNotificationIconColor = (type) => {
  switch (type) {
    case 1: return '#67C23A'  // 新增 - 绿色
    case 2: return '#E6A23C'  // 修改 - 橙色
    default: return '#409EFF' // 默认 - 蓝色
  }
}

const formatTime = (timeString) => {
  if (!timeString) return ''
  try {
    const date = new Date(timeString)
    const now = new Date()
    const diffMs = now - date
    const diffMins = Math.floor(diffMs / (1000 * 60))
    const diffHours = Math.floor(diffMs / (1000 * 60 * 60))
    const diffDays = Math.floor(diffMs / (1000 * 60 * 60 * 24))
    
    if (diffMins < 1) {
      return '刚刚'
    } else if (diffMins < 60) {
      return `${diffMins}分钟前`
    } else if (diffHours < 24) {
      return `${diffHours}小时前`
    } else if (diffDays < 7) {
      return `${diffDays}天前`
    } else {
      return date.toLocaleString('zh-CN', {
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit'
      })
    }
  } catch (error) {
    return timeString
  }
}

// WebSocket消息处理器
const handleWebSocketMessage = async (notification) => {
  
  // 立即刷新通知列表，确保数量实时更新
  await refreshNotifications()
  
  // 然后触发动画效果
  triggerNotificationAnimation()
}

// 触发通知动画
const triggerNotificationAnimation = () => {
  // 徽章弹跳动画
  badgeJustUpdated.value = true
  setTimeout(() => {
    badgeJustUpdated.value = false
  }, 600)
  
  // 按钮震动动画
  newNotificationReceived.value = true
  setTimeout(() => {
    newNotificationReceived.value = false
  }, 1000)
}

// 事件处理函数
const handleNotificationUpdate = async (event) => {
  await refreshNotifications()
}

// 生命周期钩子
onMounted(async () => {
  await ensureWebSocketConnected()
  await refreshNotifications()
  
  // 注册WebSocket消息处理器
  websocketService.addMessageHandler(handleWebSocketMessage)
  
  // 监听通知状态变化事件
  window.addEventListener('newNotification', handleNotificationUpdate)
  window.addEventListener('notificationRead', handleNotificationUpdate)
  window.addEventListener('allNotificationsRead', handleNotificationUpdate)
  window.addEventListener('notificationRemoved', handleNotificationUpdate)
  window.addEventListener('notificationsCleared', handleNotificationUpdate)
  document.addEventListener('visibilitychange', handleVisibilityChange)
  
  // 定期刷新连接状态
  statusInterval = setInterval(() => {
    isConnected.value = websocketService.isConnected()
    refreshNotifications()
  }, 5000)
})

onUnmounted(() => {
  if (statusInterval) {
    clearInterval(statusInterval)
    statusInterval = null
  }
  document.removeEventListener('visibilitychange', handleVisibilityChange)
  window.removeEventListener('newNotification', handleNotificationUpdate)
  window.removeEventListener('notificationRead', handleNotificationUpdate)
  window.removeEventListener('allNotificationsRead', handleNotificationUpdate)
  window.removeEventListener('notificationRemoved', handleNotificationUpdate)
  window.removeEventListener('notificationsCleared', handleNotificationUpdate)
  websocketService.removeMessageHandler(handleWebSocketMessage)
  websocketService.disconnect()
})
</script>

<style scoped>
.notification-panel {
  position: relative;
}
.notification-panel :deep(.notification-drawer) {
  border-top-left-radius: 18px;
  border-bottom-left-radius: 18px;
  box-shadow: -8px 0 20px rgba(15, 23, 42, 0.18);
  background: #f8fafc;
}

.notification-panel :deep(.notification-drawer__body) {
  padding: 20px 20px 16px;
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f8fafc;
}

.notification-badge {
  position: relative;
}

.badge-bounce {
  animation: badgeBounce 0.6s ease-out;
}

.btn-shake {
  animation: buttonShake 0.5s ease-in-out;
}

.notification-btn-active {
  animation: pulse 2s infinite;
}

.notification-btn-new {
  animation: newPulse 1.5s infinite;
}

@keyframes pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(64, 158, 255, 0.7);
  }
  70% {
    box-shadow: 0 0 0 10px rgba(64, 158, 255, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(64, 158, 255, 0);
  }
}

@keyframes newPulse {
  0% {
    box-shadow: 0 0 0 0 rgba(245, 108, 108, 0.8);
  }
  50% {
    box-shadow: 0 0 0 8px rgba(245, 108, 108, 0.2);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(245, 108, 108, 0);
  }
}

@keyframes badgeBounce {
  0% {
    transform: scale(1);
  }
  20% {
    transform: scale(1.25);
  }
  40% {
    transform: scale(0.95);
  }
  60% {
    transform: scale(1.1);
  }
  80% {
    transform: scale(0.98);
  }
  100% {
    transform: scale(1);
  }
}

@keyframes buttonShake {
  0%, 100% {
    transform: translateX(0);
  }
  10%, 30%, 50%, 70%, 90% {
    transform: translateX(-2px) rotate(-1deg);
  }
  20%, 40%, 60%, 80% {
    transform: translateX(2px) rotate(1deg);
  }
}

.notification-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 0 0 16px 0;
  border-bottom: 1px solid #ebeef5;
  margin-bottom: 16px;
}

.toolbar-left {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.connection-status {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #606266;
}

.notification-stats {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.toolbar-right {
  display: flex;
  gap: 8px;
}

.notification-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.empty-state {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 200px;
}

.notification-items {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.notification-item {
  display: flex;
  align-items: flex-start;
  padding: 12px;
  border-radius: 8px;
  border: 1px solid #ebeef5;
  background-color: #ffffff;
  cursor: pointer;
  transition: all 0.3s ease;
}

.notification-item:hover {
  border-color: #409EFF;
  box-shadow: 0 2px 8px rgba(64, 158, 255, 0.1);
}

.notification-item.unread {
  background-color: #f0f9ff;
  border-color: #409EFF;
}

.notification-item.is-new {
  background: linear-gradient(135deg, #fef0f0 0%, #f0f9ff 100%);
  border-color: #F56C6C;
  border-width: 2px;
  position: relative;
  overflow: hidden;
}

.notification-item.is-new::before {
  content: '';
  position: absolute;
  top: 0;
  left: -100%;
  width: 100%;
  height: 100%;
  background: linear-gradient(90deg, transparent, rgba(245, 108, 108, 0.2), transparent);
  animation: shimmer 2s infinite;
}

@keyframes shimmer {
  0% {
    left: -100%;
  }
  100% {
    left: 100%;
  }
}

.notification-icon {
  margin-right: 12px;
  margin-top: 2px;
}

.notification-content {
  flex: 1;
  min-width: 0;
}

.notification-title {
  font-weight: 500;
  color: #303133;
  margin-bottom: 4px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.notification-message {
  font-size: 14px;
  color: #606266;
  margin-bottom: 4px;
  line-height: 1.4;
}

.notification-time {
  font-size: 12px;
  color: #909399;
}

.new-tag {
  animation: glow 1.5s ease-in-out infinite alternate;
}

.unread-tag {
  opacity: 0.8;
}

@keyframes glow {
  from {
    box-shadow: 0 0 5px rgba(245, 108, 108, 0.5);
  }
  to {
    box-shadow: 0 0 10px rgba(245, 108, 108, 0.8);
  }
}

.notification-actions {
  margin-left: 8px;
  opacity: 0;
  transition: opacity 0.3s ease;
}

.notification-item:hover .notification-actions {
  opacity: 1;
}

.notification-footer {
  display: flex;
  justify-content: space-between;
  padding: 16px 0 0 0;
  border-top: 1px solid #ebeef5;
}

/* 滚动条样式 */
.notification-list::-webkit-scrollbar {
  width: 6px;
}

.notification-list::-webkit-scrollbar-track {
  background: #f1f1f1;
  border-radius: 3px;
}

.notification-list::-webkit-scrollbar-thumb {
  background: #c1c1c1;
  border-radius: 3px;
}

.notification-list::-webkit-scrollbar-thumb:hover {
  background: #a8a8a8;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .notification-toolbar {
    flex-direction: column;
    gap: 12px;
    align-items: stretch;
  }
  
  .toolbar-right {
    justify-content: center;
  }
  
  .notification-footer {
    flex-direction: column;
    gap: 8px;
  }

  .notification-item {
    padding: 12px;
  }

  .notification-content {
    gap: 8px;
  }

  .notification-title {
    font-size: 14px;
  }

  .notification-message {
    font-size: 13px;
  }

  .notification-time {
    font-size: 12px;
  }
}

@media (max-width: 480px) {
  .notification-item {
    padding: 10px;
  }

  .notification-title {
    font-size: 13px;
  }

  .notification-message {
    font-size: 12px;
  }
}

/* 触摸优化 */
@media (hover: none) and (pointer: coarse) {
  .notification-item {
    min-height: 60px;
  }

  .notification-actions .el-button {
    min-width: 44px;
    min-height: 44px;
  }

  .notification-footer .el-button {
    min-height: 44px;
    font-size: 16px;
  }
}
</style>
