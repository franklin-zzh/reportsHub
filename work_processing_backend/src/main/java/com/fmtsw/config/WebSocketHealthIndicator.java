package com.fmtsw.config;

import com.fmtsw.service.WebSocketNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * WebSocket连接健康检查指标
 * 监控活跃的WebSocket连接数量
 */
@Component
@RequiredArgsConstructor
public class WebSocketHealthIndicator implements HealthIndicator {

    private final WebSocketNotificationService webSocketService;

    @Override
    public Health health() {
        try {
            int activeConnections = webSocketService.getActiveConnectionCount();

            // 如果活跃连接数过多，可能表示有连接泄漏
            if (activeConnections > 1000) {
                return Health.down()
                        .withDetail("activeConnections", activeConnections)
                        .withDetail("status", "TOO_MANY_CONNECTIONS")
                        .withDetail("message", "活跃连接数过多，可能存在连接泄漏")
                        .build();
            }

            return Health.up()
                    .withDetail("activeConnections", activeConnections)
                    .withDetail("status", "NORMAL")
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .withDetail("status", "ERROR")
                    .build();
        }
    }
}
