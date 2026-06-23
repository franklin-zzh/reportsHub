package com.fmtsw.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 异步写入请求审计日志到数据库
 */
@Service
public class RequestAuditService {

    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor taskExecutor;

    @Autowired
    public RequestAuditService(JdbcTemplate jdbcTemplate, TaskExecutor taskExecutor) {
        this.jdbcTemplate = jdbcTemplate;
        this.taskExecutor = taskExecutor;
    }

    /**
     * 异步记录审计条目。
     *
     * @param username        操作用户名，可能为null
     * @param endpoint        endpoint名称或路径（不含前导/）
     * @param method          HTTP方法
     * @param ip              客户端IP
     * @param resultCode      HTTP 状态码
     * @param requestPayload  请求体（可为null）
     * @param responsePayload 响应体（可为null）
     */
    public void record(String username, String endpoint, String method, String ip, int resultCode, String requestPayload, String responsePayload) {
        final String finalUsername = username != null ? username : "ANONYMOUS";
        final String finalEndpoint = endpoint != null ? endpoint : "";
        final String finalMethod = method != null ? method : "GET";
        final String finalIp = ip != null ? ip : "0.0.0.0";
        final String finalReq = requestPayload;
        final String finalResp = responsePayload;
        final int finalCode = resultCode;
        final LocalDateTime now = LocalDateTime.now();

        taskExecutor.execute(() -> {
            try {
                String sql = "INSERT INTO actuator_access_log(username, endpoint, method, ip, result_code, request_payload, response_payload, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                jdbcTemplate.update(sql, new Object[]{finalUsername, finalEndpoint, finalMethod, finalIp, finalCode, finalReq, finalResp, now});
            } catch (Exception ex) {
                // 忽略审计写入错误，避免影响主流程
            }
        });
    }
}


