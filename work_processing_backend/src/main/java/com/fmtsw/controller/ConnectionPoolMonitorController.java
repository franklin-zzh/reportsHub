package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.service.ConnectionPoolMonitorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 连接池监控控制器
 * 提供连接池状态监控接口，用于观察连接数变化
 * 
 * @author fmtsw
 */
@RestController
@RequestMapping("/api/monitor")
@Slf4j
public class ConnectionPoolMonitorController {

    @Autowired
    private ConnectionPoolMonitorService connectionPoolMonitorService;

    /**
     * 获取所有连接池状态
     * GET /api/monitor/connections
     * 
     * @return 所有连接池状态信息
     */
    @PreAuthorize("hasAuthority('monitor:connections')")
    @GetMapping("/connections")
    public ApiResponse<Map<String, Object>> getAllConnectionPoolStatus() {
        try {
            Map<String, Object> status = connectionPoolMonitorService.getAllConnectionPoolStatus();
            return ApiResponse.success(status);
        } catch (Exception e) {
            log.error("获取连接池状态失败", e);
            return ApiResponse.error("获取连接池状态失败: " + e.getMessage());
        }
    }

    /**
     * 获取 MySQL 连接池状态
     * GET /api/monitor/mysql
     * 
     * @return MySQL 连接池状态信息
     */
    @PreAuthorize("hasAuthority('monitor:mysql')")
    @GetMapping("/mysql")
    public ApiResponse<Map<String, Object>> getMysqlConnectionPoolStatus() {
        try {
            Map<String, Object> status = connectionPoolMonitorService.getMysqlConnectionPoolStatus();
            return ApiResponse.success(status);
        } catch (Exception e) {
            log.error("获取 MySQL 连接池状态失败", e);
            return ApiResponse.error("获取 MySQL 连接池状态失败: " + e.getMessage());
        }
    }

    /**
     * 获取 Redis 连接池状态
     * GET /api/monitor/redis
     * 
     * @return Redis 连接池状态信息
     */
    @PreAuthorize("hasAuthority('monitor:redis')")
    @GetMapping("/redis")
    public ApiResponse<Map<String, Object>> getRedisConnectionPoolStatus() {
        try {
            Map<String, Object> status = connectionPoolMonitorService.getRedisConnectionPoolStatus();
            return ApiResponse.success(status);
        } catch (Exception e) {
            log.error("获取 Redis 连接池状态失败", e);
            return ApiResponse.error("获取 Redis 连接池状态失败: " + e.getMessage());
        }
    }

    /**
     * 获取 RabbitMQ 连接状态
     * GET /api/monitor/rabbitmq
     * 
     * @return RabbitMQ 连接状态信息
     */
    @PreAuthorize("hasAuthority('monitor:rabbitmq')")
    @GetMapping("/rabbitmq")
    public ApiResponse<Map<String, Object>> getRabbitMqConnectionStatus() {
        try {
            Map<String, Object> status = connectionPoolMonitorService.getRabbitMqConnectionStatus();
            return ApiResponse.success(status);
        } catch (Exception e) {
            log.error("获取 RabbitMQ 连接状态失败", e);
            return ApiResponse.error("获取 RabbitMQ 连接状态失败: " + e.getMessage());
        }
    }

    /**
     * 获取线程池状态
     * GET /api/monitor/threadpool
     * 
     * @return 线程池状态信息
     */
    @PreAuthorize("hasAuthority('monitor:threadpool')")
    @GetMapping("/threadpool")
    public ApiResponse<Map<String, Object>> getThreadPoolStatus() {
        try {
            Map<String, Object> status = connectionPoolMonitorService.getThreadPoolStatus();
            return ApiResponse.success(status);
        } catch (Exception e) {
            log.error("获取线程池状态失败", e);
            return ApiResponse.error("获取线程池状态失败: " + e.getMessage());
        }
    }


}

