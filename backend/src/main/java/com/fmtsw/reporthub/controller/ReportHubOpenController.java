package com.fmtsw.reporthub.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.PageResult;
import com.fmtsw.reporthub.dto.AgentIngestRequestDto;
import com.fmtsw.reporthub.dto.HospitalAckRequestDto;
import com.fmtsw.reporthub.dto.ReportQueryRequestDto;
import com.fmtsw.reporthub.dto.ReportRowDto;
import com.fmtsw.reporthub.service.ReportHubDispatchService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * ReportHub 面向医院与外部调用的开放接口 (无需系统 JWT，走开放鉴权或只读直连)
 */
@RestController
@RequestMapping("/api/open/v1/reports")
@RequiredArgsConstructor
@Slf4j
public class ReportHubOpenController {

    private final ReportHubDispatchService dispatchService;

    @Value("${business.report-push.agent-token:}")
    private String configuredAgentToken;

    /**
     * 极简只读直链 (医生在 HIS/LIS 点击直接打开 PDF 预览)
     * <p>
     * 浏览器请求直接 302 重定向至阿里云 OSS 预签名只读直链。
     * 支持传 hospitalId + barCode (样本管编码) 或直接传 reportId。
     * </p>
     */
    @GetMapping("/view")
    public void viewReport(
            @RequestParam(value = "hospitalId", required = false) String hospitalId,
            @RequestParam(value = "barCode", required = false) String barCode,
            @RequestParam(value = "reportId", required = false) String reportId,
            HttpServletResponse response) throws IOException {
        try {
            String presignedUrl = dispatchService.generatePreviewUrl(hospitalId, barCode, reportId);
            response.sendRedirect(presignedUrl);
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        } catch (SecurityException e) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (Exception e) {
            log.error("生成只读预览链接异常", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "报告读取失败: " + e.getMessage());
        }
    }

    /**
     * 根据样本管编码 (tubeId/barCode) 或 实验室送检单号 (sampleCode) 直接查询物理报告路径与元数据
     */
    @GetMapping("/path")
    public ApiResponse<Map<String, Object>> getReportPath(
            @RequestParam(value = "tubeId", required = false) String tubeId,
            @RequestParam(value = "barCode", required = false) String barCode,
            @RequestParam(value = "sampleCode", required = false) String sampleCode) {
        String queryTube = tubeId != null && !tubeId.trim().isEmpty() ? tubeId.trim() : (barCode != null && !barCode.trim().isEmpty() ? barCode.trim() : null);
        Map<String, Object> result = dispatchService.queryReportPhysicalPath(queryTube, sampleCode != null ? sampleCode.trim() : null);
        return ApiResponse.success(result);
    }

    /**
     * 医院主动拉取报告列表 (Pull 模式)
     */
    @PostMapping("/query")
    public ApiResponse<PageResult<ReportRowDto>> queryReports(
            @RequestHeader(value = "X-FMT-AppKey", required = false) String appKey,
            @RequestHeader(value = "X-Hospital-Id", required = false) String headerHospitalId,
            @RequestBody(required = false) ReportQueryRequestDto request) {
        String hospitalId = headerHospitalId != null && !headerHospitalId.trim().isEmpty() ? headerHospitalId : appKey;
        if (hospitalId == null || hospitalId.trim().isEmpty()) {
            return ApiResponse.custom(401, "缺少医院标识请求头 (X-FMT-AppKey 或 X-Hospital-Id)", null);
        }
        ReportQueryRequestDto query = request != null ? request : new ReportQueryRequestDto();
        PageResult<ReportRowDto> result = dispatchService.queryReportsByHospital(hospitalId.trim(), query);
        return ApiResponse.success(result);
    }

    /**
     * 医院主动拉取每日对账数据 (Reconciliation 模式)
     */
    @GetMapping("/reconciliation")
    public ApiResponse<com.fmtsw.reporthub.dto.HospitalReconciliationResponseDto> getReconciliation(
            @RequestHeader(value = "X-FMT-AppKey", required = false) String appKey,
            @RequestHeader(value = "X-Hospital-Id", required = false) String headerHospitalId,
            @RequestParam(value = "hospitalId", required = false) String paramHospitalId,
            @RequestParam(value = "date", required = false) String date) {
        String hospitalId = headerHospitalId != null && !headerHospitalId.trim().isEmpty() ? headerHospitalId : appKey;
        if (hospitalId == null || hospitalId.trim().isEmpty()) {
            hospitalId = paramHospitalId;
        }
        if (hospitalId == null || hospitalId.trim().isEmpty()) {
            return ApiResponse.custom(401, "缺少医院标识 (X-FMT-AppKey / X-Hospital-Id / hospitalId)", null);
        }
        com.fmtsw.reporthub.dto.HospitalReconciliationResponseDto result = dispatchService.getHospitalReconciliation(hospitalId.trim(), date);
        return ApiResponse.success(result);
    }

    /**
     * 接收医院 LIS 异步业务回执 (ACK)
     */
    @PostMapping("/{reportId}/ack")
    public ApiResponse<Void> receiveHospitalAck(
            @PathVariable("reportId") String reportId,
            @Valid @RequestBody HospitalAckRequestDto request) {
        request.setReportId(reportId);
        boolean ok = dispatchService.processHospitalAck(request);
        return ok ? ApiResponse.success() : ApiResponse.error("回执记录未找到或处理失败");
    }

    /**
     * Edge Agent 报告批量上报与自动分发触发
     */
    @PostMapping("/agent/ingest")
    public ApiResponse<Map<String, Object>> agentIngest(
            @RequestHeader(value = "X-Agent-Token", required = false) String token,
            @Valid @RequestBody AgentIngestRequestDto request) {
        if (configuredAgentToken != null && !configuredAgentToken.trim().isEmpty()) {
            if (token == null || !configuredAgentToken.trim().equals(token.trim())) {
                log.warn("Agent 同步鉴权失败: token 不匹配");
                return ApiResponse.custom(401, "X-Agent-Token 无效", null);
            }
        }
        Map<String, Object> result = dispatchService.ingestReports(request);
        return ApiResponse.success(result);
    }
}
