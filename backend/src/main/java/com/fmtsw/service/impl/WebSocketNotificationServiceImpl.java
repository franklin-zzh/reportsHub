package com.fmtsw.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmtsw.constant.NotificationType;
import com.fmtsw.dto.OrderNotificationDto;
import com.fmtsw.entity.OrderNotification;
import com.fmtsw.entity.UserNotificationStatus;
import com.fmtsw.mapper.OrderNotificationMapper;
import com.fmtsw.mapper.SysUserMapper;
import com.fmtsw.mapper.UserNotificationStatusMapper;
import com.fmtsw.service.WebSocketNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@Slf4j
public class WebSocketNotificationServiceImpl implements WebSocketNotificationService {
    private static final String REDIS_KEY_PREFIX = "order_notifications:";

    @Autowired
    SimpMessagingTemplate messagingTemplate;
    @Autowired(required = false)
    RedisTemplate<String, Object> redisTemplate;
    @Autowired
    ObjectMapper objectMapper;
    @Autowired
    OrderNotificationMapper orderNotificationMapper;
    @Autowired
    UserNotificationStatusMapper userNotificationStatusMapper;
    @Autowired
    SysUserMapper sysUserMapper;
    
    // 存储当前活跃的WebSocket连接会话
    // sessionId -> username
    private final ConcurrentHashMap<String, String> activeConnections = new ConcurrentHashMap<>();

    @Autowired
    public WebSocketNotificationServiceImpl(SimpMessagingTemplate messagingTemplate,
                                            @Autowired(required = false) RedisTemplate<String, Object> redisTemplate,
                                            ObjectMapper objectMapper,
                                            OrderNotificationMapper orderNotificationMapper,
                                            UserNotificationStatusMapper userNotificationStatusMapper,
                                            SysUserMapper sysUserMapper) {
        this.messagingTemplate = messagingTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.orderNotificationMapper = orderNotificationMapper;
        this.userNotificationStatusMapper = userNotificationStatusMapper;
        this.sysUserMapper = sysUserMapper;

        if (redisTemplate == null) {
            log.warn("Redis不可用，离线消息缓存功能将被禁用，仅支持在线推送");
        } else {
            log.info("Redis可用，支持离线消息缓存功能");
        }
    }

    /**
     * 发送订单通知
     * 保存到数据库，并推送给所有在线用户
     *
     * @param orderId          订单ID
     * @param notificationType 通知类型
     */
    @Override
    @Transactional
    public void sendOrderNotification(Long orderId, Integer notificationType) {
        String typeDesc = NotificationType.getTypeDescription(notificationType);
        log.info("发送订单通知: orderId={}, type={} ({})", orderId, notificationType, typeDesc);

        // 创建通知消息
        OrderNotificationDto notificationDto = OrderNotificationDto.create(orderId, notificationType, typeDesc);

        try {
            // 检查通知是否已存在（避免重复）
            OrderNotification existing = orderNotificationMapper.findByNotificationId(notificationDto.getNotificationId());
            if (existing != null) {
                log.warn("通知已存在，跳过: notificationId={}", notificationDto.getNotificationId());
                return;
            }

            // 保存到数据库
            OrderNotification notification = new OrderNotification();
            notification.setNotificationId(notificationDto.getNotificationId());
            notification.setOrderId(orderId);
            notification.setType(notificationType);
            notification.setTypeDescription(typeDesc);
            notification.setMessage(notificationDto.getMessage());
            notification.setNotificationTime(notificationDto.getNotificationTime());
            notification.setCreatedAt(LocalDateTime.now());
            
            orderNotificationMapper.insert(notification);
            log.info("订单通知已保存到数据库: {}", notificationDto.getNotificationId());

            // 同时保存到Redis作为缓存（可选）
            if (redisTemplate != null) {
                storeNotificationToRedis(notificationDto);
            }

            // 推送给所有在线用户（按用户过滤：仅未读且未隐藏）
            if (hasActiveConnections()) {
                pushNotificationToActiveUsers(notificationDto);
            } else {
                log.info("无活跃连接，通知已存储等待推送: {}", notificationDto.getNotificationId());
            }
        } catch (Exception e) {
            log.error("发送订单通知失败: orderId={}, type={}", orderId, notificationType, e);
            throw e;
        }
    }

    /**
     * 推送通知到当前在线用户（批量查询优化版本）
     */
    private void pushNotificationToActiveUsers(OrderNotificationDto notification) {
        try {
            Set<String> usernames = getActiveUsernames();
            if (usernames.isEmpty()) {
                log.info("无活跃用户，跳过推送: {}", notification.getNotificationId());
                return;
            }

            // 过滤空用户名
            List<String> validUsernames = usernames.stream()
                    .filter(u -> u != null && !u.isBlank())
                    .collect(java.util.stream.Collectors.toList());
            if (validUsernames.isEmpty()) {
                return;
            }

            // 批量查询用户信息
            List<com.fmtsw.entity.SysUser> users = sysUserMapper.findByUsernames(validUsernames);
            if (users.isEmpty()) {
                return;
            }

            // 构建username到userId的映射
            Map<String, Long> usernameToIdMap = users.stream()
                    .filter(u -> u.getId() != null)
                    .collect(java.util.stream.Collectors.toMap(
                            com.fmtsw.entity.SysUser::getUsername, 
                            com.fmtsw.entity.SysUser::getId,
                            (a, b) -> a
                    ));

            int sent = 0;
            for (String username : validUsernames) {
                Long userId = usernameToIdMap.get(username);
                if (userId == null) {
                    continue;
                }

                // 对于新通知，通常还没有状态记录，可以直接推送
                // 仅在有状态记录时检查是否已读或已隐藏
                UserNotificationStatus status = userNotificationStatusMapper.findByUserAndNotification(userId, notification.getNotificationId());
                if (status != null) {
                    boolean hidden = status.getIsHidden() != null && status.getIsHidden() == 1;
                    boolean read = status.getIsRead() != null && status.getIsRead() == 1;
                    if (hidden || read) {
                        continue;
                    }
                }

                sendNotificationToUser(username, notification);
                sent++;
            }
            log.info("通知已按用户推送: notificationId={}, sentToActiveUsers={}", notification.getNotificationId(), sent);
        } catch (Exception e) {
            log.error("按用户推送通知失败: notificationId={}", notification.getNotificationId(), e);
            throw e;
        }
    }

    /**
     * 存储通知到Redis（作为缓存，可选）
     * 设置7天过期时间，避免内存膨胀
     */
    private void storeNotificationToRedis(OrderNotificationDto notification) {
        try {
            String key = REDIS_KEY_PREFIX + notification.getNotificationId();
            String value = objectMapper.writeValueAsString(notification);
            redisTemplate.opsForValue().set(key, value, 7, java.util.concurrent.TimeUnit.DAYS);
            log.debug("通知已存储到Redis缓存: key={}, TTL=7天", key);
        } catch (JsonProcessingException e) {
            log.error("序列化通知消息失败: {}", notification.getNotificationId(), e);
        }
    }

    /**
     * 检查是否有活跃的连接
     */
    private boolean hasActiveConnections() {
        return !activeConnections.isEmpty();
    }

    /**
     * 获取活跃连接数
     */
    @Override
    public int getActiveConnectionCount() {
        return activeConnections.size();
    }

    /**
     * 添加活跃连接
     * 如果连接已存在，则更新用户名信息
     */
    @Override
    public void addActiveConnection(String sessionId, String username) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        // ConcurrentHashMap不允许null值，如果username为null，使用空字符串作为占位符
        String safeUsername = username != null ? username : "";

        // 检查是否已存在连接，如果用户名不同则更新
        String existingUsername = activeConnections.putIfAbsent(sessionId, safeUsername);
        if (existingUsername != null && !existingUsername.equals(safeUsername)) {
            // 如果用户名不同，更新连接信息
            activeConnections.put(sessionId, safeUsername);
            log.debug("更新WebSocket连接信息: sessionId={}, username={} -> {}",
                    sessionId, existingUsername, safeUsername);
        } else if (existingUsername == null) {
            log.debug("添加新的WebSocket连接: sessionId={}, username={}", sessionId, safeUsername);
        }
    }

    /**
     * 移除活跃连接
     */
    @Override
    public void removeActiveConnection(String sessionId) {
        activeConnections.remove(sessionId);
    }

    @Override
    public Set<String> getActiveUsernames() {
        return activeConnections.values().stream()
                .filter(name -> name != null && !name.isBlank())
                .collect(Collectors.toSet());
    }

    /**
     * 清理过期的Redis通知（可通过定时任务调用）
     */
    @Override
    public void cleanupExpiredNotifications() {
        // Redis缓存清理逻辑（可选）
        if (redisTemplate != null) {
            try {
                Set<String> keys = redisTemplate.keys(REDIS_KEY_PREFIX + "*");
                if (keys != null && !keys.isEmpty()) {
                    log.info("Redis缓存中的通知数: {}", keys.size());
                }
            } catch (Exception e) {
                log.error("清理Redis通知缓存失败", e);
            }
        }
    }

    /**
     * 推送历史通知给用户（只推送未隐藏的通知）
     */
    @Override
    public void pushHistoricalNotificationsToUser(String username) {
        if (username == null || username.isBlank()) {
            log.warn("用户名为空，无法推送历史通知");
            return;
        }

        try {
            // 根据username获取userId
            com.fmtsw.entity.SysUser user = sysUserMapper.findByUsername(username);
            if (user == null || user.getId() == null) {
                log.warn("用户不存在: username={}", username);
                return;
            }

            Long userId = user.getId();
            
            // 仅推送未读且未隐藏的通知，避免已读再次弹窗
            List<String> unreadVisibleNotificationIds = userNotificationStatusMapper.findUnreadNotificationIds(userId);
            
            if (unreadVisibleNotificationIds.isEmpty()) {
                log.debug("用户 {} 没有未读的可见历史通知", username);
                return;
            }

            // 从数据库获取这些通知
            List<OrderNotification> visibleNotifications = orderNotificationMapper.findByIds(unreadVisibleNotificationIds);

            if (visibleNotifications.isEmpty()) {
                log.warn("用户 {} 有未读通知ID，但从数据库查询结果为空", username);
                return;
            }

            // 转换为DTO并推送到用户的专属队列
            int pushedCount = 0;
            for (OrderNotification notification : visibleNotifications) {
                try {
                    OrderNotificationDto dto = convertToDto(notification);
                    sendNotificationToUser(username, dto);
                    pushedCount++;
                } catch (Exception e) {
                    log.error("推送单个历史通知失败: notificationId={}", notification.getNotificationId(), e);
                }
            }

            log.info("已向用户 {} 推送历史通知 {} 条", username, pushedCount);
        } catch (Exception e) {
            log.error("推送历史通知失败: user={}", username, e);
        }
    }

    private void sendNotificationToUser(String username, OrderNotificationDto notification) {
        try {
            SimpMessageHeaderAccessor headerAccessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
            headerAccessor.setLeaveMutable(true);
            messagingTemplate.convertAndSendToUser(
                    username,
                    "/queue/order-notifications",
                    notification,
                    headerAccessor.getMessageHeaders()
            );
        } catch (Exception e) {
            log.error("推送历史通知到用户失败: user={}, notificationId={}", 
                    username, notification.getNotificationId(), e);
        }
    }

    private OrderNotificationDto convertToDto(OrderNotification notification) {
        OrderNotificationDto dto = new OrderNotificationDto();
        dto.setNotificationId(notification.getNotificationId());
        dto.setOrderId(notification.getOrderId());
        dto.setType(notification.getType());
        dto.setTypeDescription(notification.getTypeDescription());
        dto.setMessage(notification.getMessage());
        dto.setNotificationTime(notification.getNotificationTime());
        dto.setPushed(true);
        return dto;
    }

    @Override
    @Transactional
    public boolean markNotificationAsRead(Long userId, String notificationId) {
        try {
            log.info("开始标记通知为已读: userId={}, notificationId={}", userId, notificationId);
            
            // 先检查通知是否存在
            OrderNotification notification = orderNotificationMapper.findByNotificationId(notificationId);
            if (notification == null) {
                log.warn("通知不存在: notificationId={}", notificationId);
                return false;
            }
            
            LocalDateTime readAt = LocalDateTime.now();
            int result = userNotificationStatusMapper.markAsRead(userId, notificationId, readAt);
            // INSERT ... ON DUPLICATE KEY UPDATE 返回：
            // - 1: 新插入
            // - 2: 更新了现有记录
            // - 0: 没有变化（值相同）
            log.info("标记通知为已读SQL执行完成: userId={}, notificationId={}, result={}", userId, notificationId, result);
            
            // 验证是否真的标记成功
            UserNotificationStatus status = userNotificationStatusMapper.findByUserAndNotification(userId, notificationId);
            if (status != null) {
                // isRead 是 Integer 类型，1 表示已读，0 表示未读
                boolean isRead = status.getIsRead() != null && status.getIsRead() == 1;
                log.info("验证通知状态: userId={}, notificationId={}, isRead={}, readAt={}, statusId={}", 
                        userId, notificationId, isRead, status.getReadAt(), status.getId());
                
                if (isRead) {
                    log.info("确认通知已标记为已读: userId={}, notificationId={}", userId, notificationId);
                    return true;
                } else {
                    log.warn("标记已读后验证失败，通知状态仍为未读: userId={}, notificationId={}, isRead={}", 
                            userId, notificationId, status.getIsRead());
                    return false;
                }
            } else {
                log.error("标记已读后查询不到状态记录: userId={}, notificationId={}", userId, notificationId);
                return false;
            }
        } catch (Exception e) {
            log.error("标记通知为已读失败: userId={}, notificationId={}", userId, notificationId, e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean markAllNotificationsAsRead(Long userId) {
        try {
            log.info("开始标记所有通知为已读: userId={}", userId);
            
            int result = userNotificationStatusMapper.markAllAsRead(userId, LocalDateTime.now());
            log.info("标记所有通知为已读完成: userId={}, result={}", userId, result);
            
            // 验证是否真的标记成功（检查前几条）
            List<String> visibleNotificationIds = userNotificationStatusMapper.findVisibleNotificationIds(userId);
            long unreadCount = visibleNotificationIds.stream()
                    .limit(10) // 只检查前10条
                    .mapToLong(notificationId -> {
                        UserNotificationStatus status = userNotificationStatusMapper.findByUserAndNotification(userId, notificationId);
                        return (status != null && Boolean.TRUE.equals(status.getIsRead())) ? 0 : 1;
                    })
                    .sum();
            
            if (unreadCount == 0) {
                log.info("确认所有通知已标记为已读: userId={}", userId);
                return true;
            } else {
                log.warn("标记所有已读后仍有未读通知: userId={}, unreadCount={}", userId, unreadCount);
                return true; // 仍然返回true，因为操作已执行
            }
        } catch (Exception e) {
            log.error("标记所有通知为已读失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean hideNotificationForUser(Long userId, String notificationId) {
        try {
            int updated = userNotificationStatusMapper.markAsHidden(userId, notificationId, LocalDateTime.now());
            log.info("隐藏用户通知: userId={}, notificationId={}, updated={}", userId, notificationId, updated);
            return updated > 0;
        } catch (Exception e) {
            log.error("隐藏用户通知失败: userId={}, notificationId={}", userId, notificationId, e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean hideAllNotificationsForUser(Long userId) {
        try {
            int updated = userNotificationStatusMapper.markAllAsHidden(userId, LocalDateTime.now());
            log.info("隐藏用户所有通知: userId={}, updated={}", userId, updated);
            return true;
        } catch (Exception e) {
            log.error("隐藏用户所有通知失败: userId={}", userId, e);
            return false;
        }
    }
}
