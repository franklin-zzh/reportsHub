package com.fmtsw.config;

import com.fmtsw.service.WebSocketNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

import java.security.Principal;

/**
 * WebSocket事件监听器
 * 监听连接和断开事件，自动推送通知
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    private final WebSocketNotificationService notificationService;

    /**
     * 监听WebSocket连接事件
     * 当有新用户连接时自动推送通知
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        Principal principal = event.getUser();
        
        log.info("WebSocket连接建立: sessionId={}, principal={}", 
                sessionId, principal != null ? principal.getName() : "null");
        
        // 添加到活跃连接（带用户名，用于后续按用户过滤推送）
        notificationService.addActiveConnection(sessionId, principal != null ? principal.getName() : null);

        if (principal != null) {
            notificationService.pushHistoricalNotificationsToUser(principal.getName());
        } else {
            log.warn("WebSocket连接缺少用户信息: sessionId={}", sessionId);
        }
    }

    /**
     * 监听STOMP订阅事件（当客户端订阅主题时触发）
     * 此时STOMP连接已经完全建立，确保连接被记录并推送历史通知
     */
    @EventListener
    public void handleSessionSubscribeEvent(SessionSubscribeEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        String destination = headerAccessor.getDestination();
        Principal principal = event.getUser();
        
        // 确保连接被记录
        notificationService.addActiveConnection(sessionId, principal != null ? principal.getName() : null);
        
        // 当用户订阅通知主题时，推送历史通知
        if (principal != null && destination != null && destination.contains("order-notifications")) {
            log.info("用户订阅通知队列，推送历史通知: user={}", principal.getName());
            notificationService.pushHistoricalNotificationsToUser(principal.getName());
        }
    }

    /**
     * 监听WebSocket断开事件
     */
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        log.info("WebSocket连接断开: sessionId={}", sessionId);
        
        // 从活跃连接中移除
        notificationService.removeActiveConnection(sessionId);
    }
}
