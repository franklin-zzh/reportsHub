package com.fmtsw.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.HashMap;
import java.util.Map;

/**
 * 前端 RUM 指标接收接口
 */
@RestController
@RequestMapping("/api/monitor")
@Slf4j
public class MonitorController {
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public MonitorController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostMapping(value = "/rum", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> receiveRum(@RequestBody Map<String, Object> payload, HttpServletRequest request) {
        Map<String, Object> resp = new HashMap<>();
        try {
            // 获取客户端信息
            String clientIp = request != null ? request.getRemoteAddr() : "0.0.0.0";
            String name = payload.get("name") != null ? String.valueOf(payload.get("name")) : null;
            Double value = null;
            try {
                Object v = payload.get("value");
                if (v != null) value = Double.parseDouble(String.valueOf(v));
            } catch (Exception ignored) {}
            String metricId = payload.get("id") != null ? String.valueOf(payload.get("id")) : null;
            Double delta = null;
            try {
                Object d = payload.get("delta");
                if (d != null) delta = Double.parseDouble(String.valueOf(d));
            } catch (Exception ignored) {}
            String page = payload.get("page") != null ? String.valueOf(payload.get("page")) : null;
            String title = payload.get("title") != null ? String.valueOf(payload.get("title")) : null;
            String appVersion = payload.get("appVersion") != null ? String.valueOf(payload.get("appVersion")) : null;
            String userAgent = payload.get("userAgent") != null ? String.valueOf(payload.get("userAgent")) : null;

            log.info("RUM metric received: name={}, value={}, page={}, ip={}, payload={}", name, value, page, clientIp, payload);

            // 持久化到 rum_metrics 表（如果表存在）
            try {
                String sql = "INSERT INTO rum_metrics(metric_name, metric_value, metric_id, delta, page, title, app_version, user_agent, client_ip, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())";
                jdbcTemplate.update(sql, name, value, metricId, delta, page, title, appVersion, userAgent, clientIp);
            } catch (Exception dbEx) {
                log.warn("写入 rum_metrics 失败，忽略并继续", dbEx);
            }

            resp.put("code", 200);
            resp.put("msg", "success");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            log.warn("处理 RUM 指标时出错", e);
            resp.put("code", 500);
            resp.put("msg", "接收失败");
            return ResponseEntity.status(500).body(resp);
        }
    }
}


