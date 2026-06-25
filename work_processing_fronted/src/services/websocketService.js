import SockJS from 'sockjs-client/dist/sockjs'
import { Stomp } from '@stomp/stompjs'
import { ElNotification } from 'element-plus'
import config, { getWebSocketUrl, isConsoleLogEnabled } from '../config/index.js'
import apiClient, { get, post, put, del } from '../api/httpClient.js'

/**
 * WebSocket通知服务
 * 负责建立WebSocket连接，接收和处理订单通知
 */
class WebSocketService {
  constructor() {
    this.stompClient = null
    this.connected = false
    this.reconnectInterval = null
    this.reconnectAttempts = 0
    this.maxReconnectAttempts = config.WS_RECONNECT_ATTEMPTS
    this.reconnectDelay = config.WS_RECONNECT_DELAY
    this.messageHandlers = []
    this.notifications = []
    this.maxNotifications = config.NOTIFICATION_MAX_COUNT
    this.heartbeatInterval = 25000 // 25s 心跳间隔
    this.heartbeatTimer = null
    this.subscriptionSet = new Set()
    this.reconnectBackoffBase = 1000
    this.reconnectBackoffMax = 30000
    
    // 绑定方法上下文
    this.connect = this.connect.bind(this)
    this.disconnect = this.disconnect.bind(this)
    this.onConnected = this.onConnected.bind(this)
    this.onError = this.onError.bind(this)
    this.onMessageReceived = this.onMessageReceived.bind(this)
  }

  /**
   * 建立WebSocket连接
   */
  async connect() {
    if (this.connected) {
      return Promise.resolve()
    }

    return new Promise((resolve, reject) => {
      try {
        
        // 创建SockJS连接，附带 JWT token 作为查询参数，用于后端鉴权
        const token = localStorage.getItem('access_token') || ''
        const url = token ? `${getWebSocketUrl()}?token=${encodeURIComponent(token)}` : getWebSocketUrl()
        const socket = new SockJS(url)
        this.stompClient = Stomp.over(socket)
        
        // 根据环境配置调试信息
        this.stompClient.debug = isConsoleLogEnabled() ? 
          function(str) { console.log('STOMP:', str) } : 
          function(str) { /* 生产环境禁用调试信息 */ }
        
        // 连接到WebSocket服务器
        this.stompClient.connect(
          {}, // 连接头
          (frame) => {
            this.onConnected(frame)
            resolve()
          },
          (error) => {
            this.onError(error)
            reject(error)
          }
        )
      } catch (error) {
        reject(error)
      }
    })
  }

  /**
   * 连接成功回调
   */
  onConnected(frame) {
    this.connected = true
    this.reconnectAttempts = 0
    
    // 清除重连定时器
    if (this.reconnectInterval) {
      clearInterval(this.reconnectInterval)
      this.reconnectInterval = null
    }
    
    // 启动心跳（定期发送空消息以保持连接活跃）
    this.startHeartbeat()
    
    // 订阅订单通知主题（实时推送）
    this.subscribeOnce('/topic/order-notifications', (message) => {
      this.onMessageReceived(message)
    })

    // 订阅用户专属队列（补发历史通知）
    this.subscribeOnce('/user/queue/order-notifications', (message) => {
      this.onMessageReceived(message)
    })
    
    // 显示连接成功提示
    ElNotification({
      title: '连接成功',
      message: 'WebSocket连接已建立，您将收到实时订单通知',
      type: 'success',
      duration: 3000,
      position: 'top-right'
    })
  }

  /**
   * 连接错误回调
   */
  onError(error) {
    this.connected = false
    
    // 显示连接错误提示
    ElNotification({
      title: '连接失败',
      message: 'WebSocket连接失败，正在尝试重新连接...',
      type: 'warning',
      duration: 3000,
      position: 'top-right'
    })
    
    // 尝试重连
    this.scheduleReconnect()
  }

  /**
   * 接收消息回调
   */
  onMessageReceived(message) {
    try {
      const notification = JSON.parse(message.body)
      
      // 存储通知到本地
      this.addNotification(notification)
      
      // 显示通知提示
      this.showNotification(notification)
      
      // 触发注册的消息处理器
      this.messageHandlers.forEach(handler => {
        try {
          handler(notification)
        } catch (error) {
        }
      })
      
    } catch (error) {
    }
  }

  startHeartbeat() {
    this.stopHeartbeat()
    try {
      this.heartbeatTimer = setInterval(() => {
        try {
          if (this.stompClient && this.connected) {
            // 发送心跳（空消息，或可发送ping到后端）
            this.stompClient.send('/app/ping', {}, JSON.stringify({ t: Date.now() }))
          }
        } catch (e) {
          // 忽略发送心跳时的错误
        }
      }, this.heartbeatInterval)
    } catch (e) {
    }
  }

  stopHeartbeat() {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  /**
   * 订阅但防止重复订阅
   */
  subscribeOnce(destination, handler) {
    if (this.subscriptionSet.has(destination)) return
    try {
      const sub = this.stompClient.subscribe(destination, handler)
      if (sub) {
        this.subscriptionSet.add(destination)
      }
    } catch (e) {
      // ignore
    }
  }

  /**
   * 显示通知提示
   */
  showNotification(notification) {
    const { orderId, type, typeDescription, message, notificationTime } = notification
    
    // 确定通知类型和图标
    let notificationType = 'info'
    let icon = '📋'
    
    if (type === 1) { // 新增订单
      notificationType = 'success'
      icon = '✅'
    } else if (type === 2) { // 修改订单
      notificationType = 'warning'
      icon = '✏️'
    }
    
    // 播放通知音效
    this.playNotificationSound()
    
    // 显示Element Plus通知
    ElNotification({
      title: `${icon} ${typeDescription}订单通知`,
      message: `订单号：${orderId}\n${message}\n时间：${notificationTime}`,
      type: notificationType,
      duration: 8000,
      position: 'top-right',
      showClose: true,
      onClick: () => {
        // 点击通知时的处理（可以跳转到订单详情）
        // 这里可以添加跳转到订单详情的逻辑
      }
    })
  }

  /**
   * 播放通知音效
   */
  playNotificationSound() {
    try {
      // 创建音频上下文（兼容性处理）
      const audioContext = new (window.AudioContext || window.webkitAudioContext)()
      
      // 创建简单的提示音
      const oscillator = audioContext.createOscillator()
      const gainNode = audioContext.createGain()
      
      oscillator.connect(gainNode)
      gainNode.connect(audioContext.destination)
      
      // 设置音调和音量
      oscillator.frequency.setValueAtTime(800, audioContext.currentTime)
      gainNode.gain.setValueAtTime(0.1, audioContext.currentTime)
      gainNode.gain.exponentialRampToValueAtTime(0.01, audioContext.currentTime + 0.5)
      
      // 播放音效
      oscillator.start(audioContext.currentTime)
      oscillator.stop(audioContext.currentTime + 0.5)
    } catch (error) {
    }
  }

  /**
   * 添加通知到本地存储
   */
  addNotification(notification) {
    // 添加接收时间戳和新通知标记
    notification.receivedAt = new Date().toISOString()
    notification.read = false // 新通知默认为未读
    notification.isNew = true // 标记为新通知
    
    // 添加唯一ID（如果没有的话）
    if (!notification.notificationId) {
      notification.notificationId = `notify_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`
    }
    
    // 先去重，再添加到通知列表开头
    if (notification.notificationId) {
      const existingIndex = this.notifications.findIndex(
        (item) => item.notificationId === notification.notificationId
      )
      if (existingIndex !== -1) {
        this.notifications.splice(existingIndex, 1)
      }
    }
    this.notifications.unshift(notification)
    
    // 限制通知数量
    if (this.notifications.length > this.maxNotifications) {
      this.notifications = this.notifications.slice(0, this.maxNotifications)
    }
    
    // 持久化到localStorage
    this.saveNotificationsToLocalStorage()
    
    // 触发新通知事件
    this.onNewNotification(notification)
  }

  /**
   * 新通知事件处理
   */
  onNewNotification(notification) {
    // 可以在这里添加更多新通知的处理逻辑
    
    // 触发自定义事件，供其他组件监听
    if (typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent('newNotification', { 
        detail: { 
          notification, 
          totalUnread: this.getUnreadCount(),
          totalNew: this.getNewCount()
        } 
      }))
    }
  }

  /**
   * 保存通知到localStorage
   */
  saveNotificationsToLocalStorage() {
    try {
      // 保存完整的通知数据，包括状态信息
      const notificationData = {
        notifications: this.notifications,
        lastSavedAt: new Date().toISOString(),
        version: '1.0' // 版本号，用于未来兼容性处理
      }
      localStorage.setItem('order_notifications', JSON.stringify(notificationData))
      
      // 单独保存状态信息，用于快速检索
      const statusMap = {}
      this.notifications.forEach(n => {
        statusMap[n.notificationId] = {
          read: n.read,
          isNew: n.isNew,
          receivedAt: n.receivedAt
        }
      })
      localStorage.setItem('notification_status_map', JSON.stringify(statusMap))
      
    } catch (error) {
    }
  }

  /**
   * 从localStorage加载通知
   */
  loadNotificationsFromLocalStorage() {
    try {
      const stored = localStorage.getItem('order_notifications')
      if (stored) {
        const data = JSON.parse(stored)
        
        // 兼容旧版本数据格式
        if (Array.isArray(data)) {
          this.notifications = data
        } else if (data.notifications) {
          this.notifications = data.notifications
        }
        
        // 加载状态映射并应用
        this.loadAndApplyNotificationStates()
        
        // 清理过期通知（超过30天的）
        this.cleanupOldNotifications()
      }
    } catch (error) {
      this.notifications = []
    }
  }

  /**
   * 加载并应用通知状态
   */
  loadAndApplyNotificationStates() {
    try {
      const statusMap = localStorage.getItem('notification_status_map')
      if (statusMap) {
        const states = JSON.parse(statusMap)
        this.notifications.forEach(notification => {
          const state = states[notification.notificationId]
          if (state) {
            notification.read = state.read
            notification.isNew = state.isNew
            if (state.receivedAt) {
              notification.receivedAt = state.receivedAt
            }
          }
        })
      }
    } catch (error) {
    }
  }

  /**
   * 清理过期通知
   */
  cleanupOldNotifications() {
    const daysAgo = new Date()
    daysAgo.setDate(daysAgo.getDate() - config.NOTIFICATION_CLEANUP_DAYS)
    
    const oldCount = this.notifications.length
    this.notifications = this.notifications.filter(notification => {
      const notificationDate = new Date(notification.receivedAt || notification.notificationTime)
      return notificationDate > daysAgo
    })
    
    if (this.notifications.length < oldCount) {
      this.saveNotificationsToLocalStorage()
    }
  }

  /**
   * 计划重连
   */
  scheduleReconnect() {
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      ElNotification({
        title: '连接失败',
        message: '无法建立WebSocket连接，请检查网络或刷新页面重试',
        type: 'error',
        duration: 0, // 不自动关闭
        position: 'top-right'
      })
      return
    }
    
    this.reconnectAttempts++
    // 指数退避
    const backoff = Math.min(this.reconnectBackoffBase * Math.pow(2, this.reconnectAttempts - 1), this.reconnectBackoffMax)
    const delay = Math.max(this.reconnectDelay, backoff)
    this.reconnectInterval = setTimeout(() => {
      this.connect().catch(error => {
      })
    }, delay)
  }

  /**
   * 断开连接
   */
  disconnect() {
    if (this.reconnectInterval) {
      clearInterval(this.reconnectInterval)
      this.reconnectInterval = null
    }
    
    if (this.stompClient && this.connected) {
      try {
        this.stompClient.disconnect(() => {
        })
      } catch (e) {
      }
    }
    
    this.stopHeartbeat()
    this.connected = false
    this.stompClient = null
    this.reconnectAttempts = 0
    this.subscriptionSet.clear()
  }

  /**
   * 注册消息处理器
   */
  addMessageHandler(handler) {
    if (typeof handler === 'function') {
      this.messageHandlers.push(handler)
    }
  }

  /**
   * 移除消息处理器
   */
  removeMessageHandler(handler) {
    const index = this.messageHandlers.indexOf(handler)
    if (index > -1) {
      this.messageHandlers.splice(index, 1)
    }
  }

  /**
   * 获取连接状态
   */
  isConnected() {
    return this.connected
  }

  /**
   * 获取通知列表
   */
  getNotifications() {
    return this.notifications
  }

  /**
   * 获取未读通知数量
   */
  getUnreadCount() {
    return this.notifications.filter(n => !n.read).length
  }

  /**
   * 获取新通知数量（标记为新的且未读的通知）
   */
  getNewCount() {
    return this.notifications.filter(n => n.isNew && !n.read).length
  }

  /**
   * 标记通知为已读（同时同步到服务器）
   */
  async markAsRead(notificationId) {
    const notification = this.notifications.find(n => n.notificationId === notificationId)
    if (notification) {
      // 先更新本地状态
      notification.read = true
      notification.isNew = false // 已读的同时也不再是新通知
      this.saveNotificationsToLocalStorage()
      
      // 同步到服务器
      try {
        await this.markNotificationAsReadOnServer(notificationId)
      } catch (error) {
        console.error('同步已读状态到服务器失败:', error)
        // 即使服务器同步失败，也保持本地已读状态
      }
      
      // 触发状态更新事件
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('notificationRead', { 
          detail: { 
            notificationId,
            totalUnread: this.getUnreadCount(),
            totalNew: this.getNewCount()
          } 
        }))
      }
    }
  }

  /**
   * 标记所有通知为已读（同时同步到服务器）
   */
  async markAllAsRead() {
    // 先更新本地状态
    this.notifications.forEach(n => {
      n.read = true
      n.isNew = false
    })
    this.saveNotificationsToLocalStorage()
    
    // 同步到服务器
    try {
      await this.markAllNotificationsAsReadOnServer()
    } catch (error) {
      console.error('同步已读状态到服务器失败:', error)
      // 即使服务器同步失败，也保持本地已读状态
    }
    
    // 触发状态更新事件
    if (typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent('allNotificationsRead', { 
        detail: { 
          totalUnread: 0,
          totalNew: 0
        } 
      }))
    }
  }

  /**
   * 清空通知（同时清空Redis和本地存储）
   */
  async clearNotifications() {
    try {
      // 调用后端API清空Redis中的通知
      await this.clearAllNotificationsFromServer()
      
      // 清空本地通知
      this.notifications = []
      this.saveNotificationsToLocalStorage()
      
      // 触发清空事件
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('notificationsCleared'))
      }
      
      return true
    } catch (error) {
      console.error('清空通知失败:', error)
      // 即使服务器请求失败，也清空本地通知
      this.notifications = []
      this.saveNotificationsToLocalStorage()
      
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('notificationsCleared'))
      }
      
      return false
    }
  }

  /**
   * 删除指定通知（同时删除Redis和本地存储）
   */
  async removeNotification(notificationId) {
    try {
      // 调用后端API删除Redis中的通知
      await this.deleteNotificationFromServer(notificationId)
      
      // 删除本地通知
      this.notifications = this.notifications.filter(n => n.notificationId !== notificationId)
      this.saveNotificationsToLocalStorage()
      
      // 触发状态更新事件
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('notificationRemoved', { 
          detail: { 
            notificationId,
            totalUnread: this.getUnreadCount(),
            totalNew: this.getNewCount()
          } 
        }))
      }
      
      return true
    } catch (error) {
      console.error('删除通知失败:', error)
      // 即使服务器请求失败，也删除本地通知
      this.notifications = this.notifications.filter(n => n.notificationId !== notificationId)
      this.saveNotificationsToLocalStorage()
      
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('notificationRemoved', { 
          detail: { 
            notificationId,
            totalUnread: this.getUnreadCount(),
            totalNew: this.getNewCount()
          } 
        }))
      }
      
      return false
    }
  }

  /**
   * 发送测试消息（用于调试）
   */
  sendTestMessage() {
    if (this.stompClient && this.connected) {
      this.stompClient.send('/app/test-notification', {}, JSON.stringify({
        message: '这是一条测试消息'
      }))
    } else {
    }
  }

  /**
   * 调用后端API删除指定通知（隐藏当前用户的通知）
   */
  async deleteNotificationFromServer(notificationId) {
    try {
      const result = await del(`/api/order/notification/${encodeURIComponent(notificationId)}`)
      if (result && result.code !== 200) {
        throw new Error(result.msg || '删除通知失败')
      }
      console.log('通知已从服务器隐藏:', notificationId)
      return true
    } catch (error) {
      console.error('删除服务器通知失败:', error)
      throw error
    }
  }

  /**
   * 调用后端API清空所有通知（隐藏当前用户的所有通知）
   */
  async clearAllNotificationsFromServer() {
    try {
      const result = await del('/api/order/notifications')
      if (result && result.code !== 200) {
        throw new Error(result.msg || '清空通知失败')
      }
      console.log('所有通知已从服务器隐藏')
      return true
    } catch (error) {
      console.error('清空服务器通知失败:', error)
      throw error
    }
  }

  /**
   * 调用后端API标记通知为已读
   */
  async markNotificationAsReadOnServer(notificationId) {
    try {
      const result = await put(`/api/order/notification/${encodeURIComponent(notificationId)}/read`)
      if (result && result.code !== 200) {
        throw new Error(result.msg || '标记已读失败')
      }
      console.log('通知已标记为已读:', notificationId)
      return true
    } catch (error) {
      console.error('标记通知为已读失败:', error)
      throw error
    }
  }

  /**
   * 调用后端API标记所有通知为已读
   */
  async markAllNotificationsAsReadOnServer() {
    try {
      const result = await put('/api/order/notifications/read')
      if (result && result.code !== 200) {
        throw new Error(result.msg || '标记所有已读失败')
      }
      console.log('所有通知已标记为已读')
      return true
    } catch (error) {
      console.error('标记所有通知为已读失败:', error)
      throw error
    }
  }
}

// 创建单例实例
const websocketService = new WebSocketService()

// 页面加载时从localStorage恢复通知
websocketService.loadNotificationsFromLocalStorage()

export default websocketService
