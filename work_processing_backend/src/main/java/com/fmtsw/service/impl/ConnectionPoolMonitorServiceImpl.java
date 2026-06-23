package com.fmtsw.service.impl;

import com.fmtsw.service.ConnectionPoolMonitorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 连接池监控服务实现类
 * 
 * @author fmtsw
 */
@Service
@Slf4j
public class ConnectionPoolMonitorServiceImpl implements ConnectionPoolMonitorService {

    @Autowired(required = false)
    private DataSource dataSource;
    
    @Autowired(required = false)
    private RedisConnectionFactory redisConnectionFactory;
    
    @Autowired(required = false)
    private ConnectionFactory rabbitConnectionFactory;
    
    @Autowired(required = false)
    private TaskExecutor taskExecutor;
    
    @Autowired(required = false)
    private TaskScheduler taskScheduler;

    @Override
    public Map<String, Object> getMysqlConnectionPoolStatus() {
        Map<String, Object> status = new HashMap<>();
        
        try {
            if (dataSource == null) {
                status.put("available", false);
                status.put("error", "DataSource not configured");
                return status;
            }
            
            // 尝试获取连接来检查连接池状态
            if (dataSource instanceof org.apache.tomcat.jdbc.pool.DataSource) {
                org.apache.tomcat.jdbc.pool.DataSource tomcatDataSource = 
                    (org.apache.tomcat.jdbc.pool.DataSource) dataSource;
                
                status.put("available", true);
                status.put("type", "Tomcat JDBC Pool");
                status.put("active", tomcatDataSource.getActive());
                status.put("idle", tomcatDataSource.getIdle());
                status.put("maxActive", tomcatDataSource.getMaxActive());
                status.put("maxIdle", tomcatDataSource.getMaxIdle());
                status.put("minIdle", tomcatDataSource.getMinIdle());
                status.put("initialSize", tomcatDataSource.getInitialSize());
                status.put("maxWait", tomcatDataSource.getMaxWait());
                status.put("numActive", tomcatDataSource.getNumActive());
                status.put("numIdle", tomcatDataSource.getNumIdle());
                status.put("size", tomcatDataSource.getSize());
                status.put("waitCount", tomcatDataSource.getWaitCount());
                
                // 计算使用率
                int maxActive = tomcatDataSource.getMaxActive();
                if (maxActive > 0) {
                    double usageRate = (double) tomcatDataSource.getNumActive() / maxActive * 100;
                    status.put("usageRate", String.format("%.2f%%", usageRate));
                } else {
                    status.put("usageRate", "N/A (unlimited)");
                }
                
                // 检查是否有连接泄漏（通过反射获取，因为方法可能不存在）
                try {
                    java.lang.reflect.Method getAbandonedMethod = tomcatDataSource.getClass()
                        .getMethod("getAbandoned");
                    int abandoned = (Integer) getAbandonedMethod.invoke(tomcatDataSource);
                    if (abandoned > 0) {
                        status.put("abandonedConnections", abandoned);
                        status.put("warning", "发现疑似泄漏的连接");
                    }
                } catch (Exception e) {
                    // 方法不存在或调用失败，忽略
                    log.debug("无法获取废弃连接数", e);
                }
                
            } else {
                // 其他类型的 DataSource，尝试简单连接测试
                try (Connection conn = dataSource.getConnection()) {
                    status.put("available", true);
                    status.put("type", dataSource.getClass().getSimpleName());
                    status.put("testConnection", "OK");
                }
            }
            
        } catch (Exception e) {
            log.error("获取 MySQL 连接池状态失败", e);
            status.put("available", false);
            status.put("error", e.getMessage());
        }
        
        return status;
    }

    @Override
    public Map<String, Object> getRedisConnectionPoolStatus() {
        Map<String, Object> status = new HashMap<>();
        
        try {
            if (redisConnectionFactory == null) {
                status.put("available", false);
                status.put("error", "RedisConnectionFactory not configured");
                return status;
            }
            
            status.put("available", true);
            status.put("type", redisConnectionFactory.getClass().getSimpleName());
            
            if (redisConnectionFactory instanceof LettuceConnectionFactory) {
                LettuceConnectionFactory lettuceFactory = (LettuceConnectionFactory) redisConnectionFactory;
                
                status.put("host", lettuceFactory.getHostName());
                status.put("port", lettuceFactory.getPort());
                status.put("database", lettuceFactory.getDatabase());
                // getTimeout() 返回 long 类型（毫秒）
                long timeoutMillis = lettuceFactory.getTimeout();
                status.put("timeout", timeoutMillis + "ms");
                
                // 尝试获取连接来测试
                try {
                    lettuceFactory.getConnection().close();
                    status.put("testConnection", "OK");
                } catch (Exception e) {
                    status.put("testConnection", "FAILED: " + e.getMessage());
                }
                
                // Lettuce 连接池信息（如果使用连接池）
                if (lettuceFactory.getClientConfiguration() instanceof LettucePoolingClientConfiguration) {
                    status.put("poolingEnabled", true);
                    // Lettuce 的连接池信息需要通过 JMX 或其他方式获取
                    status.put("note", "Lettuce connection pool metrics available via JMX");
                } else {
                    status.put("poolingEnabled", false);
                    status.put("note", "Using shared connection");
                }
            }
            
        } catch (Exception e) {
            log.error("获取 Redis 连接池状态失败", e);
            status.put("available", false);
            status.put("error", e.getMessage());
        }
        
        return status;
    }

    @Override
    public Map<String, Object> getRabbitMqConnectionStatus() {
        Map<String, Object> status = new HashMap<>();
        
        try {
            if (rabbitConnectionFactory == null) {
                status.put("available", false);
                status.put("error", "RabbitMQ ConnectionFactory not configured");
                return status;
            }
            
            status.put("available", true);
            status.put("type", rabbitConnectionFactory.getClass().getSimpleName());
            
            // 尝试获取连接来测试
            try {
                org.springframework.amqp.rabbit.connection.Connection connection = 
                    rabbitConnectionFactory.createConnection();
                if (connection != null && connection.isOpen()) {
                    status.put("testConnection", "OK");
                    status.put("connectionOpen", true);
                    connection.close();
                } else {
                    status.put("testConnection", "FAILED: Connection not open");
                    status.put("connectionOpen", false);
                }
            } catch (Exception e) {
                status.put("testConnection", "FAILED: " + e.getMessage());
                status.put("connectionOpen", false);
            }
            
            // 如果是 CachingConnectionFactory，可以获取更多信息
            if (rabbitConnectionFactory instanceof CachingConnectionFactory) {
                CachingConnectionFactory cachingFactory = (CachingConnectionFactory) rabbitConnectionFactory;
                status.put("host", cachingFactory.getHost());
                status.put("port", cachingFactory.getPort());
                status.put("virtualHost", cachingFactory.getVirtualHost());
                status.put("username", cachingFactory.getUsername());
                status.put("channelCacheSize", cachingFactory.getChannelCacheSize());
                status.put("connectionCacheSize", cachingFactory.getConnectionCacheSize());
            }
            
        } catch (Exception e) {
            log.error("获取 RabbitMQ 连接状态失败", e);
            status.put("available", false);
            status.put("error", e.getMessage());
        }
        
        return status;
    }

    @Override
    public Map<String, Object> getThreadPoolStatus() {
        Map<String, Object> status = new HashMap<>();
        
        try {
            // JVM 线程信息
            ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
            status.put("jvmThreadCount", threadBean.getThreadCount());
            status.put("jvmPeakThreadCount", threadBean.getPeakThreadCount());
            status.put("jvmTotalStartedThreadCount", threadBean.getTotalStartedThreadCount());
            status.put("jvmDaemonThreadCount", threadBean.getDaemonThreadCount());
            
            // TaskExecutor 线程池状态
            if (taskExecutor instanceof ThreadPoolTaskExecutor) {
                ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) taskExecutor;
                ThreadPoolExecutor threadPool = executor.getThreadPoolExecutor();
                
                Map<String, Object> executorStatus = new HashMap<>();
                executorStatus.put("corePoolSize", threadPool.getCorePoolSize());
                executorStatus.put("maximumPoolSize", threadPool.getMaximumPoolSize());
                executorStatus.put("activeCount", threadPool.getActiveCount());
                executorStatus.put("poolSize", threadPool.getPoolSize());
                executorStatus.put("queueSize", threadPool.getQueue().size());
                executorStatus.put("completedTaskCount", threadPool.getCompletedTaskCount());
                executorStatus.put("taskCount", threadPool.getTaskCount());
                executorStatus.put("largestPoolSize", threadPool.getLargestPoolSize());
                
                status.put("taskExecutor", executorStatus);
            }
            
            // TaskScheduler 线程池状态
            if (taskScheduler instanceof ThreadPoolTaskScheduler) {
                ThreadPoolTaskScheduler scheduler = (ThreadPoolTaskScheduler) taskScheduler;
                ThreadPoolExecutor threadPool = scheduler.getScheduledThreadPoolExecutor();
                
                Map<String, Object> schedulerStatus = new HashMap<>();
                schedulerStatus.put("poolSize", scheduler.getPoolSize());
                schedulerStatus.put("activeCount", threadPool.getActiveCount());
                schedulerStatus.put("poolSize", threadPool.getPoolSize());
                schedulerStatus.put("queueSize", threadPool.getQueue().size());
                schedulerStatus.put("completedTaskCount", threadPool.getCompletedTaskCount());
                schedulerStatus.put("taskCount", threadPool.getTaskCount());
                
                status.put("taskScheduler", schedulerStatus);
            }
            
        } catch (Exception e) {
            log.error("获取线程池状态失败", e);
            status.put("error", e.getMessage());
        }
        
        return status;
    }

    @Override
    public Map<String, Object> getAllConnectionPoolStatus() {
        Map<String, Object> allStatus = new HashMap<>();
        
        allStatus.put("timestamp", System.currentTimeMillis());
        allStatus.put("mysql", getMysqlConnectionPoolStatus());
        allStatus.put("redis", getRedisConnectionPoolStatus());
        allStatus.put("rabbitmq", getRabbitMqConnectionStatus());
        allStatus.put("threadPool", getThreadPoolStatus());
        
        // 汇总健康状态
        boolean allHealthy = true;
        @SuppressWarnings("unchecked")
        Map<String, Object> mysqlStatus = (Map<String, Object>) allStatus.get("mysql");
        if (mysqlStatus != null && !Boolean.TRUE.equals(mysqlStatus.get("available"))) {
            allHealthy = false;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> redisStatus = (Map<String, Object>) allStatus.get("redis");
        if (redisStatus != null && !Boolean.TRUE.equals(redisStatus.get("available"))) {
            allHealthy = false;
        }
        
        allStatus.put("overallHealth", allHealthy ? "HEALTHY" : "UNHEALTHY");
        
        return allStatus;
    }
}

