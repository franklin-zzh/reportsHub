package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.metrics.MetricsEndpoint;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
@RestController
@RequestMapping("/api/actuator")
@RequiredArgsConstructor
@Slf4j
public class ActuatorProxyController {

    private final HealthEndpoint healthEndpoint;
    private final MetricsEndpoint metricsEndpoint;
    private final TaskExecutor taskExecutor;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // 简单内存缓存：key -> CachedEntry
    private final ConcurrentHashMap<String, CachedEntry> cache = new ConcurrentHashMap<>();
    // 缓存默认 TTL 毫秒
    private final long defaultCacheTtlMs = TimeUnit.SECONDS.toMillis(5);

    private static class CachedEntry {
        public final Object value;
        public final long expiresAt;
        public final String serialized;

        public CachedEntry(Object value, long expiresAt, String serialized) {
            this.value = value;
            this.expiresAt = expiresAt;
            this.serialized = serialized;
        }
    }

    @Autowired
    public ActuatorProxyController(HealthEndpoint healthEndpoint,
                                   MetricsEndpoint metricsEndpoint,
                                   TaskExecutor taskExecutor,
                                   DataSource dataSource) {
        this.healthEndpoint = healthEndpoint;
        this.metricsEndpoint = metricsEndpoint;
        this.taskExecutor = taskExecutor;
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @GetMapping("/health")
    @PreAuthorize("hasAuthority('monitor:menu')")
    public ApiResponse<Object> health(HttpServletRequest request) {
        try {
            final String cacheKey = "actuator:health";
            // 先尝试从缓存读取
            CachedEntry entry = cache.get(cacheKey);
            if (entry != null && (entry.expiresAt == 0 || System.currentTimeMillis() < entry.expiresAt)) {
                logAccessAsync("health", 200, "GET", null, entry.serialized, resolveClientIp(request));
                return ApiResponse.success(entry.value);
            }

            Object health = healthEndpoint.health();
            String serialized = null;
            try { serialized = objectMapper.writeValueAsString(health); } catch (Exception ignored) {}
            cache.put(cacheKey, new CachedEntry(health, System.currentTimeMillis() + defaultCacheTtlMs, serialized));
            logAccessAsync("health", 200, "GET", null, serialized, resolveClientIp(request));
            return ApiResponse.success(health);
        } catch (Exception e) {
            logAccessAsync("health", 500, "GET", null, null, request != null ? resolveClientIp(request) : "0.0.0.0");
            log.error("获取 Actuator health 失败", e);
            return ApiResponse.error("获取 Actuator health 失败: " + e.getMessage());
        }
    }

    @GetMapping("/metrics/{name}")
    @PreAuthorize("hasAuthority('monitor:menu')")
    public ApiResponse<Object> metric(@PathVariable("name") String name, HttpServletRequest request) {
        try {
            final String cacheKey = "actuator:metrics:" + name;
            CachedEntry entry = cache.get(cacheKey);
            if (entry != null && (entry.expiresAt == 0 || System.currentTimeMillis() < entry.expiresAt)) {
                logAccessAsync("metrics/" + name, 200, "GET", null, entry.serialized, resolveClientIp(request));
                return ApiResponse.success(entry.value);
            }

            Object metric = metricsEndpoint.metric(name, null);
            String serialized = null;
            try { serialized = objectMapper.writeValueAsString(metric); } catch (Exception ignored) {}
            cache.put(cacheKey, new CachedEntry(metric, System.currentTimeMillis() + defaultCacheTtlMs, serialized));
            logAccessAsync("metrics/" + name, 200, "GET", null, serialized, resolveClientIp(request));
            return ApiResponse.success(metric);
        } catch (Exception e) {
            logAccessAsync("metrics/" + name, 500, "GET", null, null, request != null ? resolveClientIp(request) : "0.0.0.0");
            log.error("获取 Actuator metric {} 失败", name, e);
            return ApiResponse.error("获取 Actuator metric 失败: " + e.getMessage());
        }
    }

    @PostMapping("/refresh")
    @PreAuthorize("hasAuthority('monitor:actuator:refresh')")
    public ApiResponse<Object> refresh(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        try {
            String endpoint = null;
            if (body != null) endpoint = body.get("endpoint");
            if (endpoint == null || endpoint.isBlank()) {
                // 全部清理
                cache.clear();
            } else {
                cache.remove("actuator:" + endpoint);
                cache.remove("actuator:metrics:" + endpoint);
            }
            // 记录审计（异步）
            String username = getCurrentUsername();
            String clientIp = request != null ? request.getRemoteAddr() : "0.0.0.0";
            logAccessAsync("refresh:" + (endpoint == null ? "all" : endpoint), 200, "POST", username + ":" + endpoint, null, clientIp);
            return ApiResponse.success("refreshed");
        } catch (Exception e) {
            log.error("刷新 Actuator 缓存失败", e);
            return ApiResponse.error("刷新失败: " + e.getMessage());
        }
    }

    @GetMapping("/access-logs")
    @PreAuthorize("hasAuthority('monitor:actuator:menu')")
    public ApiResponse<Map<String, Object>> getAccessLogs(@RequestParam(value = "page", defaultValue = "1") int page,
                                                          @RequestParam(value = "size", defaultValue = "20") int size) {
        try {
            long offset = (long) (page - 1) * size;
            String listSql = "SELECT id, username, endpoint, method, ip, result_code, request_payload, response_payload, created_at " +
                    "FROM actuator_access_log ORDER BY created_at DESC LIMIT ?, ?";
            String countSql = "SELECT COUNT(*) FROM actuator_access_log";
            var rows = jdbcTemplate.queryForList(listSql, new Object[]{offset, size});
            Integer total = jdbcTemplate.queryForObject(countSql, Integer.class);
            Map<String, Object> result = new java.util.HashMap<>();
            result.put("items", rows);
            result.put("total", total != null ? total : 0);
            result.put("page", page);
            result.put("size", size);
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("查询 Actuator 访问审计失败", e);
            return ApiResponse.error("查询失败: " + e.getMessage());
        }
    }

    private void logAccessAsync(String endpoint, int code, String method, String requestPayload, String responsePayload, String ip) {
        try {
            String username = getCurrentUsername();
            final String finalUsername = username != null ? username : "SYSTEM";
            final String finalIp = ip != null ? ip : "0.0.0.0";
            taskExecutor.execute(() -> {
                try {
                    String sql = "INSERT INTO actuator_access_log(username, endpoint, method, ip, result_code, request_payload, response_payload, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                    jdbcTemplate.update(sql, new Object[]{finalUsername, endpoint, method, finalIp, code, requestPayload, responsePayload, LocalDateTime.now()});
                } catch (Exception ex) {
                    // 忽略审计写入错误
                    log.debug("记录Actuator访问日志失败", ex);
                }
            });
        } catch (Exception e) {
            log.debug("提交审计任务失败", e);
        }
    }

    private String getCurrentUsername() {
        try {
            var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getName() != null) return auth.getName();
        } catch (Exception ignored) {}
        return null;
    }

    /**
     * Resolve client IP from common proxy headers, fallback to request.getRemoteAddr()
     */
    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "0.0.0.0";
        String xfwd = request.getHeader("X-Forwarded-For");
        if (xfwd != null && !xfwd.isBlank()) {
            String[] parts = xfwd.split(",");
            if (parts.length > 0) return parts[0].trim();
        }
        String xReal = request.getHeader("X-Real-IP");
        if (xReal != null && !xReal.isBlank()) return xReal.trim();
        String forwarded = request.getHeader("Forwarded");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] segments = forwarded.split(";");
            for (String seg : segments) {
                seg = seg.trim();
                if (seg.startsWith("for=")) {
                    String val = seg.substring(4).trim();
                    if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                        val = val.substring(1, val.length() - 1);
                    }
                    int colon = val.indexOf(':');
                    if (colon > 0) val = val.substring(0, colon);
                    return val;
                }
            }
        }
        return request.getRemoteAddr();
    }
}


