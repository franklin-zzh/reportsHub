package com.fmtsw.reportpush.controller;

import com.fmtsw.config.ReportPushProperties;
import com.fmtsw.dto.ApiResponse;
import com.fmtsw.reportpush.dto.AgentSyncResult;
import com.fmtsw.reportpush.dto.AgentUploadRecord;
import com.fmtsw.reportpush.dto.AgentUploadRequest;
import com.fmtsw.reportpush.entity.ReportFileIndex;
import com.fmtsw.reportpush.mapper.ReportFileIndexMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地报告服务器 Agent 同步接口（Spring Security 已放行 /api/reportpush/agent/**，接口自身校验 Token）
 * <p>
 * 架构：本地 Agent 守护脚本负责「扫描本地报告目录 → 与本地订单库 samplelist 匹配 →
 * 上传 RustFS 固定 key → 上报匹配结果与上传记录」；云端 ReportPush 仅基于
 * report_file_index 表 + RustFS 工作，不直接访问本地目录（服务与异步同步解耦）。
 * </p>
 * <p>
 * 鉴权：请求头 X-Agent-Token 必须等于 business.report-push.agent-token（未配置则拒绝）。
 * </p>
 */
@RestController
@RequestMapping("/api/reportpush/agent")
@RequiredArgsConstructor
@Slf4j
public class ReportAgentController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ReportPushProperties properties;
    private final ReportFileIndexMapper reportFileIndexMapper;

    /**
     * Agent 批量上报报告索引记录（object_key 唯一，重复上报自动覆盖）
     */
    @PostMapping("/records")
    public ApiResponse<AgentSyncResult> uploadRecords(
            @RequestHeader(value = "X-Agent-Token", required = false) String token,
            @Valid @RequestBody AgentUploadRequest request) {
        if (!checkToken(token)) {
            log.warn("Agent 上报被拒绝：X-Agent-Token 无效");
            return ApiResponse.custom(401, "Agent 鉴权失败：X-Agent-Token 无效", null);
        }
        AgentSyncResult result = new AgentSyncResult();
        result.setErrors(new ArrayList<>());
        for (AgentUploadRecord r : request.getRecords()) {
            try {
                if (!StringUtils.hasText(r.getSampleCode()) || !StringUtils.hasText(r.getObjectKey())) {
                    result.setFailed(result.getFailed() + 1);
                    result.getErrors().add("sampleCode/objectKey 不能为空");
                    continue;
                }
                if (r.getObjectKey().trim().length() > 512) {
                    result.setFailed(result.getFailed() + 1);
                    result.getErrors().add("objectKey 超长（>512 字符），拒绝入库：" + r.getSampleCode());
                    continue;
                }
                ReportFileIndex idx = new ReportFileIndex();
                idx.setSampleCode(r.getSampleCode().trim());
                idx.setPatientName(trimToNull(r.getPatientName()));
                idx.setAgentName(trimToNull(r.getAgentName()));
                idx.setSellerName(trimToNull(r.getSellerName()));
                idx.setTubeId(trimToNull(r.getTubeId()));
                idx.setFileName(r.getFileName() != null ? r.getFileName().trim() : null);
                idx.setObjectKey(r.getObjectKey().trim());
                idx.setFileUrl(trimToNull(r.getFileUrl()));
                idx.setFileSize(r.getFileSize() != null ? r.getFileSize() : 0L);
                idx.setUploadedAt(parseDateTime(r.getUploadedAt()));
                idx.setMatchedBy(trimToNull(r.getMatchedBy()));
                idx.setReportDate(trimToNull(r.getReportDate()));
                reportFileIndexMapper.upsert(idx);
                result.setAccepted(result.getAccepted() + 1);
            } catch (Exception e) {
                result.setFailed(result.getFailed() + 1);
                result.getErrors().add((r.getSampleCode() == null ? "?" : r.getSampleCode()) + ": " + e.getMessage());
                log.warn("Agent 上报记录失败：sampleCode={} 原因={}", r.getSampleCode(), e.getMessage());
            }
        }
        log.info("Agent 上报完成：accepted={} failed={}", result.getAccepted(), result.getFailed());
        return ApiResponse.success(result);
    }

    /**
     * Agent 心跳/健康检查：返回索引规模与服务器时间
     */
    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health(
            @RequestHeader(value = "X-Agent-Token", required = false) String token) {
        if (!checkToken(token)) {
            return ApiResponse.custom(401, "Agent 鉴权失败：X-Agent-Token 无效", null);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("status", "UP");
        data.put("indexCount", reportFileIndexMapper.countAll());
        data.put("serverTime", LocalDateTime.now().format(FMT));
        return ApiResponse.success(data);
    }

    private boolean checkToken(String token) {
        String expected = properties.getAgentToken();
        return StringUtils.hasText(expected) && expected.equals(token);
    }

    private String trimToNull(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private LocalDateTime parseDateTime(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        try {
            return LocalDateTime.parse(s.trim(), FMT);
        } catch (Exception e) {
            return null;
        }
    }
}
