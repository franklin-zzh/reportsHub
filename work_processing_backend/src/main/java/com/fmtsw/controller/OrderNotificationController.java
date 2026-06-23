package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.security.SecurityUtils;
import com.fmtsw.service.OrderNotificationService;
import com.fmtsw.service.WebSocketNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;

/**
 * 订单通知接收控制器
 * 模块1：接收先声的HTTP通知，快速响应，并将核心参数异步发送到MQ
 */
@RestController
@RequestMapping("/api/order")
@Slf4j
public class OrderNotificationController {

    private final OrderNotificationService orderNotificationService;
    private final WebSocketNotificationService webSocketNotificationService;

    public OrderNotificationController(OrderNotificationService orderNotificationService,
                                       WebSocketNotificationService webSocketNotificationService) {
        this.orderNotificationService = orderNotificationService;
        this.webSocketNotificationService = webSocketNotificationService;
    }

    /**
     * 接收订单通知
     * GET /api/order/notify?orderId=123&type=1
     * 
     * 流程：
     * 1. 控制器接收请求，进行基本参数验证
     * 2. 立即返回 { "code": 200, "msg": "成功" }
     * 3. 将 orderId 和 type 封装成消息对象，发送至RabbitMQ
     * 4. 考虑幂等性：避免队列中充满重复消息
     * 
     * @param orderId 订单ID
     * @param type 通知类型
     * @return 响应结果
     */
    @GetMapping("/notify")
    public ApiResponse<Void> receiveOrderNotification(
            @RequestParam(required = false) Long orderId,
            @RequestParam @NotNull Integer type) {
        
        log.info("接收到订单通知: orderId={}, type={}", orderId, type);
        
        try {
            // 基本参数验证
            if (orderId == null || orderId <= 0) {
                log.warn("无效的订单ID: {}", orderId);
                return ApiResponse.error("无效的订单ID");
            }
            
            if (type == null || type < 0) {
                log.warn("无效的通知类型: {}", type);
                return ApiResponse.error("无效的通知类型");
            }
            
            // 异步处理订单通知（发送到MQ）
            // 这里不等待处理结果，立即返回成功响应
            orderNotificationService.processOrderNotification(orderId, type);
            
            log.info("订单通知接收成功: orderId={}, type={}", orderId, type);
            return ApiResponse.success();
            
        } catch (Exception e) {
            log.error("处理订单通知异常: orderId={}, type={}", orderId, type, e);
            // 即使发生异常，也返回成功，避免先声系统重复发送
            return ApiResponse.success();
        }
    }

    /**
     * 删除指定通知（仅对当前用户隐藏）
     * DELETE /api/order/notification/{notificationId}
     * 
     * @param notificationId 通知ID
     * @return 删除结果
     */
    @PreAuthorize("hasAuthority('order:notification:delete')")
    @DeleteMapping("/notification/{notificationId}")
    public ApiResponse<Void> deleteNotification(@PathVariable String notificationId) {
        log.info("隐藏通知请求: notificationId={}", notificationId);
        
        try {
            if (notificationId == null || notificationId.trim().isEmpty()) {
                log.warn("无效的通知ID: {}", notificationId);
                return ApiResponse.error("无效的通知ID");
            }
            
            Long userId = SecurityUtils.getCurrentUserId();
            if (userId == null) {
                return ApiResponse.error("无法获取当前用户信息");
            }
            
            boolean hidden = webSocketNotificationService.hideNotificationForUser(userId, notificationId);
            
            if (hidden) {
                log.info("通知已隐藏: userId={}, notificationId={}", userId, notificationId);
                return ApiResponse.success();
            } else {
                log.warn("通知删除失败，通知不存在: notificationId={}", notificationId);
                return ApiResponse.error("通知不存在或删除失败");
            }
            
        } catch (Exception e) {
            log.error("隐藏通知异常: notificationId={}", notificationId, e);
            return ApiResponse.error("隐藏通知失败: " + e.getMessage());
        }
    }

    /**
     * 清空所有通知（仅对当前用户隐藏）
     * DELETE /api/order/notifications
     * 
     * @return 清空结果
     */
    @PreAuthorize("hasAuthority('order:notifications:clear')")
    @DeleteMapping("/notifications")
    public ApiResponse<Void> clearAllNotifications() {
        log.info("清空所有通知请求");
        
        try {
            Long userId = SecurityUtils.getCurrentUserId();
            if (userId == null) {
                return ApiResponse.error("无法获取当前用户信息");
            }
            
            boolean hidden = webSocketNotificationService.hideAllNotificationsForUser(userId);
            
            if (hidden) {
                log.info("所有通知已隐藏: userId={}", userId);
                return ApiResponse.success();
            } else {
                log.warn("清空通知失败: userId={}", userId);
                return ApiResponse.error("清空通知失败");
            }
            
        } catch (Exception e) {
            log.error("清空通知异常", e);
            return ApiResponse.error("清空通知失败: " + e.getMessage());
        }
    }

    /**
     * 标记通知为已读
     * PUT /api/order/notification/{notificationId}/read
     * 
     * @param notificationId 通知ID
     * @return 操作结果
     */
    @PreAuthorize("hasAuthority('order:notification:read')")
    @PutMapping("/notification/{notificationId}/read")
    public ApiResponse<Void> markNotificationAsRead(@PathVariable String notificationId) {
        log.info("标记通知为已读: notificationId={}", notificationId);
        
        try {
            if (notificationId == null || notificationId.trim().isEmpty()) {
                return ApiResponse.error("无效的通知ID");
            }
            
            Long userId = SecurityUtils.getCurrentUserId();
            if (userId == null) {
                return ApiResponse.error("无法获取当前用户信息");
            }
            
            boolean success = webSocketNotificationService.markNotificationAsRead(userId, notificationId);
            return success ? ApiResponse.success() : ApiResponse.error("标记失败");
            
        } catch (Exception e) {
            log.error("标记通知为已读异常: notificationId={}", notificationId, e);
            return ApiResponse.error("标记失败: " + e.getMessage());
        }
    }

    /**
     * 标记所有通知为已读
     * PUT /api/order/notifications/read
     * 
     * @return 操作结果
     */
    @PreAuthorize("hasAuthority('order:notification:allread')")
    @PutMapping("/notifications/read")
    public ApiResponse<Void> markAllNotificationsAsRead() {
        log.info("标记所有通知为已读");
        
        try {
            Long userId = SecurityUtils.getCurrentUserId();
            if (userId == null) {
                return ApiResponse.error("无法获取当前用户信息");
            }
            
            boolean success = webSocketNotificationService.markAllNotificationsAsRead(userId);
            return success ? ApiResponse.success() : ApiResponse.error("标记失败");
            
        } catch (Exception e) {
            log.error("标记所有通知为已读异常", e);
            return ApiResponse.error("标记失败: " + e.getMessage());
        }
    }

}
