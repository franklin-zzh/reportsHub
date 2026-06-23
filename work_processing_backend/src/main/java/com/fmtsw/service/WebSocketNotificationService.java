package com.fmtsw.service;


/**
 * WebSocket通知服务
 * 负责管理WebSocket连接，推送订单通知，处理离线缓存
 */

public interface WebSocketNotificationService {
    void sendOrderNotification(Long orderId, Integer notificationType);
    void pushHistoricalNotificationsToUser(String username);

    int getActiveConnectionCount();
    void addActiveConnection(String sessionId, String username);
    void removeActiveConnection(String sessionId);

    /**
     * 获取当前活跃用户（去重后的用户名列表）
     */
    java.util.Set<String> getActiveUsernames();
    void cleanupExpiredNotifications();
    
    /**
     * 标记用户的通知为已读
     */
    boolean markNotificationAsRead(Long userId, String notificationId);
    
    /**
     * 标记用户的所有通知为已读
     */
    boolean markAllNotificationsAsRead(Long userId);
    
    /**
     * 标记用户的通知为隐藏（用户删除）
     */
    boolean hideNotificationForUser(Long userId, String notificationId);
    
    /**
     * 标记用户的所有通知为隐藏（用户清空）
     */
    boolean hideAllNotificationsForUser(Long userId);
}
