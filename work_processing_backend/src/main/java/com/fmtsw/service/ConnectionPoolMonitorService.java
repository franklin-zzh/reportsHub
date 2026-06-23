package com.fmtsw.service;

import java.util.Map;

/**
 * 连接池监控服务接口
 * 用于监控各种连接池的状态，包括 MySQL、Redis、RabbitMQ 等
 * 
 * @author fmtsw
 */
public interface ConnectionPoolMonitorService {
    
    /**
     * 获取 MySQL 连接池状态
     * @return 连接池状态信息
     */
    Map<String, Object> getMysqlConnectionPoolStatus();
    
    /**
     * 获取 Redis 连接池状态
     * @return 连接池状态信息
     */
    Map<String, Object> getRedisConnectionPoolStatus();
    
    /**
     * 获取 RabbitMQ 连接状态
     * @return 连接状态信息
     */
    Map<String, Object> getRabbitMqConnectionStatus();
    
    /**
     * 获取线程池状态
     * @return 线程池状态信息
     */
    Map<String, Object> getThreadPoolStatus();
    
    /**
     * 获取所有连接池的汇总状态
     * @return 所有连接池状态信息
     */
    Map<String, Object> getAllConnectionPoolStatus();
}

