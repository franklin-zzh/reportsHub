package com.fmtsw.reporthub.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmtsw.dto.PageResult;
import com.fmtsw.reportpush.dto.OrderRowDto;
import com.fmtsw.reportpush.entity.ReportUserOrg;
import com.fmtsw.reportpush.mapper.ReportUserOrgMapper;
import com.fmtsw.reporthub.dto.AgentIngestRequestDto;
import com.fmtsw.reporthub.dto.HospitalAckRequestDto;
import com.fmtsw.reporthub.dto.HospitalConfigDto;
import com.fmtsw.reporthub.dto.HospitalReconciliationResponseDto;
import com.fmtsw.reporthub.dto.ReconciliationSummaryDto;
import com.fmtsw.reporthub.dto.ReportHubQueryDto;
import com.fmtsw.reporthub.dto.ReportPushPayloadDto;
import com.fmtsw.reporthub.dto.ReportQueryRequestDto;
import com.fmtsw.reporthub.dto.ReportRowDto;
import com.fmtsw.reporthub.entity.HubDeliveryAttempt;
import com.fmtsw.reporthub.entity.HubDeliveryTarget;
import com.fmtsw.reporthub.entity.HubHospitalConfig;
import com.fmtsw.reporthub.entity.HubReport;
import com.fmtsw.reporthub.entity.HubReportFile;
import com.fmtsw.reporthub.mapper.HubDeliveryAttemptMapper;
import com.fmtsw.reporthub.mapper.HubDeliveryTargetMapper;
import com.fmtsw.reporthub.mapper.HubHospitalConfigMapper;
import com.fmtsw.reporthub.mapper.HubReportFileMapper;
import com.fmtsw.reporthub.mapper.HubReportMapper;
import com.fmtsw.security.SecurityUtils;
import com.fmtsw.security.UserPrincipal;
import com.fmtsw.storage.ObjectStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportHubDispatchServiceImpl implements ReportHubDispatchService {

    private final ReportCodeResolver reportCodeResolver;
    private final HubReportMapper hubReportMapper;
    private final HubReportFileMapper hubReportFileMapper;
    private final HubHospitalConfigMapper hubHospitalConfigMapper;
    private final HubDeliveryTargetMapper hubDeliveryTargetMapper;
    private final HubDeliveryAttemptMapper hubDeliveryAttemptMapper;
    private final ObjectStorageService objectStorageService;
    private final ObjectMapper objectMapper;
    private final ReportUserOrgMapper userOrgMapper;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional
    public Map<String, Object> ingestReports(AgentIngestRequestDto request) {
        int accepted = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        if (request == null || request.getReports() == null || request.getReports().isEmpty()) {
            Map<String, Object> res = new HashMap<>();
            res.put("accepted", 0);
            res.put("failed", 0);
            return res;
        }

        for (AgentIngestRequestDto.ReportItem item : request.getReports()) {
            try {
                // 1. 尝试从 samplelist 解析对应订单信息
                OrderRowDto order = reportCodeResolver.resolveBySampleCode(item.getSampleCode());
                String tubeId = item.getTubeId();
                String patientName = item.getPatientName();
                String agentName = item.getAgentName();
                String testItem = item.getTestItem();

                if (order != null) {
                    if (tubeId == null || tubeId.trim().isEmpty()) {
                        tubeId = order.getTubeId();
                    }
                    if (patientName == null || patientName.trim().isEmpty()) {
                        patientName = order.getPatientName();
                    }
                    if (agentName == null || agentName.trim().isEmpty()) {
                        agentName = order.getAgentName();
                    }
                }

                // 2. 生成 report_id：REP_{sampleCode}_{version}
                int version = item.getVersion() != null && item.getVersion() > 0 ? item.getVersion() : 1;
                String safeSample = item.getSampleCode().trim().replaceAll("[^A-Za-z0-9]", "_");
                String reportId = "REP_" + safeSample + "_v" + version;

                // 3. 版本降级处理：若新版本大于旧版本，将旧版本 is_latest 置为 0 并标记 superseded_by
                if (version > 1) {
                    hubReportMapper.demoteOldVersions(item.getSampleCode().trim(), version, reportId);
                }

                // 4. 保存或更新 HubReport
                HubReport report = hubReportMapper.selectByReportId(reportId);
                if (report == null) {
                    report = new HubReport();
                    report.setReportId(reportId);
                    report.setSampleCode(item.getSampleCode().trim());
                    report.setTubeId(tubeId != null ? tubeId.trim() : null);
                    report.setPatientName(patientName);
                    report.setAgentName(agentName);
                    report.setTestItem(testItem);
                    report.setVersion(version);
                    report.setReportStatus("ISSUED");
                    report.setIsLatest(1);
                    report.setReportPath(item.getFilePath());
                    report.setIssuedAt(LocalDateTime.now());
                    hubReportMapper.insert(report);
                } else {
                    report.setTubeId(tubeId != null ? tubeId.trim() : report.getTubeId());
                    report.setPatientName(patientName != null ? patientName : report.getPatientName());
                    report.setAgentName(agentName != null ? agentName : report.getAgentName());
                    report.setTestItem(testItem != null ? testItem : report.getTestItem());
                    report.setReportStatus("ISSUED");
                    report.setIsLatest(1);
                    if (item.getFilePath() != null && !item.getFilePath().trim().isEmpty()) {
                        report.setReportPath(item.getFilePath().trim());
                    }
                    hubReportMapper.update(report);
                }

                // 5. 保存或更新文件资产 (HubReportFile)
                String fileType = Boolean.TRUE.equals(item.getIsDigitallySigned()) ? "RAW" : "DERIVED_COMPRESSED";
                HubReportFile reportFile = hubReportFileMapper.selectByObjectKey(item.getObjectKey().trim());
                if (reportFile == null) {
                    reportFile = new HubReportFile();
                    reportFile.setReportId(reportId);
                    reportFile.setFileType(fileType);
                    reportFile.setStorageProvider("ALIYUN_OSS");
                    reportFile.setBucketName(item.getBucketName() != null ? item.getBucketName() : "fmt-report-pdf");
                    reportFile.setObjectKey(item.getObjectKey().trim());
                    reportFile.setFileName(item.getFileName());
                    reportFile.setFilePath(item.getFilePath());
                    reportFile.setFileSize(item.getFinalSize() != null ? item.getFinalSize() : item.getRawSize());
                    reportFile.setSha256Hash(item.getSha256Hash());
                    reportFile.setIsDigitallySigned(Boolean.TRUE.equals(item.getIsDigitallySigned()) ? 1 : 0);
                    reportFile.setCompressionRatio(item.getCompressionRatio());
                    hubReportFileMapper.insert(reportFile);
                } else {
                    reportFile.setFileType(fileType);
                    reportFile.setFileName(item.getFileName());
                    if (item.getFilePath() != null && !item.getFilePath().trim().isEmpty()) {
                        reportFile.setFilePath(item.getFilePath().trim());
                    }
                    reportFile.setFileSize(item.getFinalSize() != null ? item.getFinalSize() : item.getRawSize());
                    reportFile.setSha256Hash(item.getSha256Hash());
                    reportFile.setIsDigitallySigned(Boolean.TRUE.equals(item.getIsDigitallySigned()) ? 1 : 0);
                    reportFile.setCompressionRatio(item.getCompressionRatio());
                    hubReportFileMapper.update(reportFile);
                }

                // 6. 关联医院并初始化投递目标 (HubDeliveryTarget)
                HubHospitalConfig hospital = reportCodeResolver.resolveHospitalByAgentName(agentName);
                if (hospital != null) {
                    HubDeliveryTarget target = hubDeliveryTargetMapper.selectByReportAndHospital(reportId, hospital.getHospitalId());
                    if (target == null) {
                        target = new HubDeliveryTarget();
                        target.setReportId(reportId);
                        target.setHospitalId(hospital.getHospitalId());
                        target.setBarCode(tubeId != null && !tubeId.isEmpty() ? tubeId : item.getSampleCode());
                        target.setDeliveryStatus("PENDING");
                        target.setRetryCount(0);
                        target.setFetchedCount(0);
                        hubDeliveryTargetMapper.insert(target);
                    } else {
                        target.setBarCode(tubeId != null && !tubeId.isEmpty() ? tubeId : target.getBarCode());
                        target.setDeliveryStatus("PENDING");
                        target.setRetryCount(0);
                        target.setFailReason(null);
                        hubDeliveryTargetMapper.update(target);
                    }

                    // 若医院模式为 PUSH 且配置了 pushUrl，自动触发投递
                    if ("PUSH".equalsIgnoreCase(hospital.getDispatchMode()) && hospital.getPushUrl() != null && !hospital.getPushUrl().trim().isEmpty()) {
                        try {
                            dispatchTarget(target.getId());
                        } catch (Exception dispatchEx) {
                            log.warn("自动推送异常, 已记录重试: targetId={}", target.getId(), dispatchEx);
                        }
                    }
                }

                accepted++;
            } catch (Exception e) {
                log.error("处理上报记录失败: sampleCode={}", item.getSampleCode(), e);
                failed++;
                errors.add(item.getSampleCode() + ": " + e.getMessage());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("accepted", accepted);
        result.put("failed", failed);
        if (!errors.isEmpty()) {
            result.put("errors", errors);
        }
        return result;
    }

    @Override
    public boolean dispatchTarget(Long targetId) {
        HubDeliveryTarget target = hubDeliveryTargetMapper.selectById(targetId);
        if (target == null) {
            log.warn("投递目标不存在: targetId={}", targetId);
            return false;
        }

        HubReport report = hubReportMapper.selectByReportId(target.getReportId());
        if (report == null) {
            log.warn("关联报告不存在: reportId={}", target.getReportId());
            return false;
        }

        HubHospitalConfig hospital = hubHospitalConfigMapper.selectByHospitalId(target.getHospitalId());
        if (hospital == null || hospital.getPushUrl() == null || hospital.getPushUrl().trim().isEmpty()) {
            log.warn("医院未配置有效的 Push 接收地址: hospitalId={}", target.getHospitalId());
            target.setDeliveryStatus("DEAD");
            target.setFailReason("医院未配置 Push 接收地址");
            hubDeliveryTargetMapper.update(target);
            return false;
        }

        HubReportFile file = hubReportFileMapper.selectDerivedOrRawByReportId(target.getReportId());
        if (file == null) {
            target.setDeliveryStatus("DEAD");
            target.setFailReason("未找到对应的报告文件资产");
            hubDeliveryTargetMapper.update(target);
            return false;
        }

        // 生成 7 天有效期的只读安全下载直链
        String presignedUrl = objectStorageService.generatePresignedUrl(file.getBucketName(), file.getObjectKey(), 7 * 86400);

        // 构建极简 Webhook Payload
        String eventType = report.getVersion() > 1 ? "REPORT_REVISED" : "REPORT_ISSUED";
        String eventId = "EVT_" + System.currentTimeMillis() + "_" + target.getId();
        ReportPushPayloadDto payload = ReportPushPayloadDto.builder()
                .eventId(eventId)
                .eventType(eventType)
                .hospitalCode(hospital.getHospitalId())
                .barCode(target.getBarCode())
                .orderCode(target.getHospitalOrderId())
                .fmtSampleCode(report.getSampleCode())
                .reportId(report.getReportId())
                .reportVersion(report.getVersion())
                .supersededReportId(report.getSupersededBy())
                .patientName(report.getPatientName())
                .testItem(report.getTestItem())
                .reportStatus(report.getReportStatus())
                .reportTime(report.getIssuedAt() != null ? report.getIssuedAt().format(TIME_FMT) : LocalDateTime.now().format(TIME_FMT))
                .pdfUrl(presignedUrl)
                .viewUrl("/api/open/v1/reports/view?hospitalId=" + hospital.getHospitalId() + "&barCode=" + target.getBarCode())
                .timestamp(System.currentTimeMillis())
                .build();

        // 执行 HTTP POST
        int timeoutSec = hospital.getPushTimeoutSec() != null && hospital.getPushTimeoutSec() > 0 ? hospital.getPushTimeoutSec() : 5;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutSec * 1000);
        factory.setReadTimeout(timeoutSec * 1000);
        RestTemplate restTemplate = new RestTemplate(factory);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-FMT-AppKey", hospital.getAppKey() != null ? hospital.getAppKey() : hospital.getHospitalId());
        headers.set("X-FMT-Timestamp", String.valueOf(payload.getTimestamp()));

        long start = System.currentTimeMillis();
        Integer statusCode = null;
        String respBody = null;
        String errorMsg = null;
        boolean isSuccess = false;

        try {
            String payloadJson = objectMapper.writeValueAsString(payload);
            HttpEntity<String> entity = new HttpEntity<>(payloadJson, headers);
            ResponseEntity<String> response = restTemplate.exchange(hospital.getPushUrl(), HttpMethod.POST, entity, String.class);
            statusCode = response.getStatusCode().value();
            respBody = response.getBody();
            if (statusCode >= 200 && statusCode < 300) {
                isSuccess = true;
            } else {
                errorMsg = "HTTP " + statusCode + " " + respBody;
            }
        } catch (Exception e) {
            errorMsg = e.getMessage();
            log.warn("调用医院 Webhook 失败: targetId={}, url={}, err={}", targetId, hospital.getPushUrl(), e.getMessage());
        }

        long costMs = System.currentTimeMillis() - start;

        // 记录投递尝试流水
        try {
            HubDeliveryAttempt attempt = new HubDeliveryAttempt();
            attempt.setTargetId(targetId);
            attempt.setAttemptSeq(target.getRetryCount() + 1);
            attempt.setRequestUrl(hospital.getPushUrl());
            attempt.setRequestHeaders(objectMapper.writeValueAsString(headers));
            attempt.setRequestPayload(objectMapper.writeValueAsString(payload));
            attempt.setResponseCode(statusCode);
            attempt.setResponsePayload(respBody);
            attempt.setCostMs(costMs);
            attempt.setErrorMessage(errorMsg);
            hubDeliveryAttemptMapper.insert(attempt);
        } catch (Exception logEx) {
            log.warn("记录投递流水异常: {}", logEx.getMessage());
        }

        // 更新投递状态机
        target.setLastSentTime(LocalDateTime.now());
        if (isSuccess) {
            target.setDeliveryStatus("NOTIFIED");
            target.setFailReason(null);
            hubDeliveryTargetMapper.update(target);
            log.info("报告投递成功 (NOTIFIED): targetId={}, barCode={}", targetId, target.getBarCode());
            return true;
        } else {
            int maxRetries = hospital.getMaxRetries() != null ? hospital.getMaxRetries() : 4;
            int newRetry = target.getRetryCount() + 1;
            target.setRetryCount(newRetry);
            target.setFailReason(errorMsg != null && errorMsg.length() > 900 ? errorMsg.substring(0, 900) : errorMsg);

            if (newRetry >= maxRetries) {
                target.setDeliveryStatus("DEAD");
                target.setNextRetryTime(null);
                log.warn("报告投递达最大重试，进入死信 (DEAD): targetId={}, err={}", targetId, errorMsg);
            } else {
                target.setDeliveryStatus("RETRY_SCHEDULED");
                // 退避策略: 5m, 10m, 30m, 60m
                int backoffMinutes = switch (newRetry) {
                    case 1 -> 5;
                    case 2 -> 10;
                    case 3 -> 30;
                    default -> 60;
                };
                target.setNextRetryTime(LocalDateTime.now().plusMinutes(backoffMinutes));
                log.info("报告投递失败，计划在 {} 分钟后重试: targetId={}", backoffMinutes, targetId);
            }
            hubDeliveryTargetMapper.update(target);
            return false;
        }
    }

    @Override
    public String generatePreviewUrl(String hospitalId, String barCode, String reportId) {
        HubReport report = null;
        if (reportId != null && !reportId.trim().isEmpty()) {
            report = hubReportMapper.selectByReportId(reportId.trim());
        } else if (barCode != null && !barCode.trim().isEmpty()) {
            report = hubReportMapper.selectLatestByTubeId(barCode.trim());
            if (report == null) {
                // 兼容将送检单号传入当条码查询场景
                report = hubReportMapper.selectLatestBySampleCode(barCode.trim());
            }
        }

        if (report == null) {
            throw new IllegalArgumentException("未找到对应的有效报告");
        }

        // 安全归属校验：若指定了 hospitalId，必须核对该报告归属于此医院配置的机构
        if (hospitalId != null && !hospitalId.trim().isEmpty()) {
            HubHospitalConfig config = hubHospitalConfigMapper.selectByHospitalId(hospitalId.trim());
            if (config != null && !config.getAgentName().equals(report.getAgentName())) {
                throw new SecurityException("无权查阅该报告（机构不匹配）");
            }
        }

        HubReportFile file = hubReportFileMapper.selectDerivedOrRawByReportId(report.getReportId());
        if (file == null) {
            throw new IllegalStateException("报告文件资产不存在");
        }

        // 审计累计
        List<HubDeliveryTarget> targets = hubDeliveryTargetMapper.selectByReportId(report.getReportId());
        if (targets != null && !targets.isEmpty()) {
            for (HubDeliveryTarget t : targets) {
                hubDeliveryTargetMapper.incrementFetchedCount(t.getId());
            }
        }

        // 生成 1 小时有效期的只读预览 URL
        return objectStorageService.generatePresignedUrl(file.getBucketName(), file.getObjectKey(), 3600);
    }

    @Override
    public PageResult<ReportRowDto> queryReportsByHospital(String hospitalId, ReportQueryRequestDto query) {
        HubHospitalConfig hospital = hubHospitalConfigMapper.selectByHospitalId(hospitalId);
        int page = query.getPage() != null && query.getPage() > 0 ? query.getPage() : 1;
        int size = query.getSize() != null && query.getSize() > 0 ? query.getSize() : 20;
        if (hospital == null) {
            return new PageResult<>(new ArrayList<>(), 0L, (long) size, (long) page);
        }

        int offset = (page - 1) * size;

        List<ReportRowDto> rows = hubReportMapper.queryReportRows(
                hospital.getAgentName(),
                hospitalId,
                null,
                null,
                query.getBarCode(),
                null,
                null,
                offset,
                size
        );
        long total = hubReportMapper.countReportRows(
                hospital.getAgentName(),
                hospitalId,
                null,
                null,
                query.getBarCode(),
                null,
                null
        );

        // 回填只读直链
        for (ReportRowDto r : rows) {
            try {
                r.setViewUrl(generatePreviewUrl(hospitalId, r.getTubeId(), r.getReportId()));
            } catch (Exception ignored) {
            }
        }

        return new PageResult<>(rows, total, (long) size, (long) page);
    }

    @Override
    public boolean processHospitalAck(HospitalAckRequestDto ackDto) {
        if (ackDto == null || ackDto.getHospitalCode() == null || ackDto.getBarCode() == null) {
            return false;
        }

        List<HubDeliveryTarget> targets = hubDeliveryTargetMapper.selectByHospitalAndBarcode(
                ackDto.getHospitalCode().trim(), ackDto.getBarCode().trim());

        if (targets == null || targets.isEmpty()) {
            log.warn("ACK 找不到对应的投递记录: hospitalCode={}, barCode={}", ackDto.getHospitalCode(), ackDto.getBarCode());
            return false;
        }

        HubDeliveryTarget target = targets.get(0);
        if ("SUCCESS".equalsIgnoreCase(ackDto.getAckStatus())) {
            target.setDeliveryStatus("ACKED");
            target.setAckedAt(LocalDateTime.now());
            target.setFailReason(null);
            log.info("医院 LIS 正式回执确认 (ACKED): targetId={}, barCode={}", target.getId(), target.getBarCode());
        } else {
            target.setDeliveryStatus("DEAD");
            target.setFailReason("医院LIS拒绝: " + ackDto.getRejectReason());
            log.warn("医院 LIS 拒绝回执: targetId={}, reason={}", target.getId(), ackDto.getRejectReason());
        }

        hubDeliveryTargetMapper.update(target);
        return true;
    }

    /**
     * 管理后台：多维分页查询报告分发展板
     * <p>
     * 数据隔离：销售角色（ROLE_*SALES）只能查看 report_user_org 绑定的机构；生信/超管不受限。
     * 筛选条件使用投递状态机字符串（PENDING / NOTIFIED / ACKED / DEAD 等），与订单推送状态编码无关。
     * </p>
     */
    @Override
    public PageResult<ReportRowDto> queryReportRows(ReportHubQueryDto query) {
        ReportHubQueryDto condition = query != null ? query : new ReportHubQueryDto();
        int page = condition.getPage() != null && condition.getPage() > 0 ? condition.getPage() : 1;
        int size = condition.getSize() != null && condition.getSize() > 0 ? Math.min(condition.getSize(), 200) : 20;
        int offset = (page - 1) * size;

        List<String> allowedAgents = null;
        if (isSales()) {
            allowedAgents = currentUserAgentScope();
            if (allowedAgents.isEmpty()) {
                // 销售未绑定任何机构：直接返回空集，避免越权查看
                return new PageResult<>(List.of(), 0L, (long) size, (long) page);
            }
        }

        String agentName = trimToNull(condition.getAgentName());
        String deliveryStatus = trimToNull(condition.getDeliveryStatus());
        String sampleCode = trimToNull(condition.getSampleCodeKeyword());
        String tubeId = trimToNull(condition.getTubeIdKeyword());
        String patientName = trimToNull(condition.getNameKeyword());

        List<ReportRowDto> rows = hubReportMapper.queryReportRows(
                agentName,
                null,
                deliveryStatus,
                sampleCode,
                tubeId,
                patientName,
                allowedAgents,
                offset,
                size
        );
        long total = hubReportMapper.countReportRows(
                agentName,
                null,
                deliveryStatus,
                sampleCode,
                tubeId,
                patientName,
                allowedAgents
        );

        return new PageResult<>(rows, total, (long) size, (long) page);
    }

    // ==================== 数据隔离 ====================

    /**
     * 当前登录用户是否销售角色（只能查看绑定机构）
     */
    private boolean isSales() {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal == null || principal.getRoles() == null) {
            return false;
        }
        return principal.getRoles().stream()
                .anyMatch(r -> r.getCode() != null && r.getCode().toUpperCase().endsWith("SALES"));
    }

    /**
     * 当前销售用户绑定的机构列表
     */
    private List<String> currentUserAgentScope() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return List.of();
        }
        return userOrgMapper.findByUserId(userId).stream()
                .map(ReportUserOrg::getAgentName)
                .filter(name -> name != null && !name.trim().isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * 空白字符串归一为 null，避免 MyBatis 动态 SQL 把空串当作有效筛选条件
     */
    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    public boolean retryDispatch(Long targetId) {
        HubDeliveryTarget target = hubDeliveryTargetMapper.selectById(targetId);
        if (target == null) {
            return false;
        }
        target.setDeliveryStatus("PENDING");
        target.setRetryCount(0);
        target.setNextRetryTime(null);
        hubDeliveryTargetMapper.update(target);
        return dispatchTarget(targetId);
    }

    @Override
    public int batchRetryTargets(List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Long id : targetIds) {
            try {
                if (retryDispatch(id)) {
                    count++;
                }
            } catch (Exception e) {
                log.warn("批量重试投递异常 targetId={}: {}", id, e.getMessage());
            }
        }
        return count;
    }

    @Override
    public List<ReconciliationSummaryDto> getReconciliationSummary(String date, String hospitalId) {
        if (date == null || date.trim().isEmpty()) {
            date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
        return hubDeliveryTargetMapper.selectReconciliationSummary(
                date.trim(),
                hospitalId != null && !hospitalId.trim().isEmpty() ? hospitalId.trim() : null
        );
    }

    @Override
    public List<ReportRowDto> getReconciliationDetails(String date, String hospitalId, String deliveryStatus) {
        if (date == null || date.trim().isEmpty()) {
            date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
        List<ReportRowDto> rows = hubDeliveryTargetMapper.selectReconciliationDetails(
                date.trim(),
                hospitalId != null && !hospitalId.trim().isEmpty() ? hospitalId.trim() : null,
                deliveryStatus != null && !deliveryStatus.trim().isEmpty() ? deliveryStatus.trim() : null
        );
        for (ReportRowDto r : rows) {
            try {
                r.setViewUrl(generatePreviewUrl(r.getHospitalId(), r.getTubeId(), r.getReportId()));
            } catch (Exception ignored) {
            }
        }
        return rows;
    }

    @Override
    public int batchRetryReconciliation(String date, String hospitalId) {
        if (date == null || date.trim().isEmpty()) {
            date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
        List<HubDeliveryTarget> targets = hubDeliveryTargetMapper.selectFailedTargetsForDate(
                date.trim(),
                hospitalId != null && !hospitalId.trim().isEmpty() ? hospitalId.trim() : null
        );
        int count = 0;
        for (HubDeliveryTarget t : targets) {
            try {
                if (retryDispatch(t.getId())) {
                    count++;
                }
            } catch (Exception e) {
                log.warn("对账批量重推异常 targetId={}: {}", t.getId(), e.getMessage());
            }
        }
        return count;
    }

    @Override
    public HospitalReconciliationResponseDto getHospitalReconciliation(String hospitalId, String date) {
        if (date == null || date.trim().isEmpty()) {
            date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
        List<ReportRowDto> details = getReconciliationDetails(date, hospitalId, null);
        long acked = 0;
        long notified = 0;
        long abnormal = 0;
        List<HospitalReconciliationResponseDto.ReconciliationItem> items = new ArrayList<>();

        for (ReportRowDto r : details) {
            String status = r.getDeliveryStatus();
            if ("ACKED".equalsIgnoreCase(status)) {
                acked++;
            } else if ("NOTIFIED".equalsIgnoreCase(status)) {
                notified++;
            } else {
                abnormal++;
            }

            items.add(HospitalReconciliationResponseDto.ReconciliationItem.builder()
                    .barCode(r.getTubeId())
                    .fmtSampleCode(r.getSampleCode())
                    .patientName(r.getPatientName())
                    .testItem(r.getTestItem())
                    .version(r.getVersion())
                    .deliveryStatus(status)
                    .ackedAt(r.getAckedAt() != null ? r.getAckedAt().format(TIME_FMT) : null)
                    .failReason(r.getFailReason())
                    .viewUrl("/api/open/v1/reports/view?hospitalId=" + hospitalId + "&barCode=" + r.getTubeId())
                    .build());
        }

        return HospitalReconciliationResponseDto.builder()
                .hospitalId(hospitalId)
                .date(date)
                .totalCount((long) details.size())
                .ackedCount(acked)
                .notifiedCount(notified)
                .abnormalCount(abnormal)
                .items(items)
                .build();
    }

    @Override
    public List<HubDeliveryAttempt> getDeliveryAttempts(Long targetId) {
        return hubDeliveryAttemptMapper.selectByTargetId(targetId);
    }

    @Override
    public List<HubHospitalConfig> listHospitalConfigs() {
        return hubHospitalConfigMapper.selectAll();
    }

    @Override
    public void saveHospitalConfig(HospitalConfigDto dto) {
        if (dto.getId() != null) {
            HubHospitalConfig config = hubHospitalConfigMapper.selectById(dto.getId());
            if (config != null) {
                config.setHospitalName(dto.getHospitalName());
                config.setAgentName(dto.getAgentName());
                config.setDispatchMode(dto.getDispatchMode());
                config.setPushUrl(dto.getPushUrl());
                config.setPushTimeoutSec(dto.getPushTimeoutSec());
                config.setMaxRetries(dto.getMaxRetries());
                config.setAuthPolicy(dto.getAuthPolicy());
                config.setAppKey(dto.getAppKey());
                config.setAppSecret(dto.getAppSecret());
                config.setIpWhitelist(dto.getIpWhitelist());
                config.setStatus(dto.getStatus());
                config.setRemark(dto.getRemark());
                hubHospitalConfigMapper.update(config);
                return;
            }
        }

        HubHospitalConfig config = new HubHospitalConfig();
        config.setHospitalId(dto.getHospitalId().trim());
        config.setHospitalName(dto.getHospitalName().trim());
        config.setAgentName(dto.getAgentName().trim());
        config.setDispatchMode(dto.getDispatchMode() != null ? dto.getDispatchMode() : "PUSH");
        config.setPushUrl(dto.getPushUrl());
        config.setPushTimeoutSec(dto.getPushTimeoutSec() != null ? dto.getPushTimeoutSec() : 5);
        config.setMaxRetries(dto.getMaxRetries() != null ? dto.getMaxRetries() : 4);
        config.setAuthPolicy(dto.getAuthPolicy() != null ? dto.getAuthPolicy() : "HMAC_SHA256");
        config.setAppKey(dto.getAppKey() != null ? dto.getAppKey() : dto.getHospitalId());
        config.setAppSecret(dto.getAppSecret() != null ? dto.getAppSecret() : "secret_" + System.currentTimeMillis());
        config.setIpWhitelist(dto.getIpWhitelist() != null ? dto.getIpWhitelist() : "*");
        config.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        config.setRemark(dto.getRemark());
        hubHospitalConfigMapper.insert(config);
    }

    @Override
    public void deleteHospitalConfig(Long id) {
        hubHospitalConfigMapper.deleteById(id);
    }

    @Override
    public Map<String, Object> queryReportPhysicalPath(String tubeId, String sampleCode) {
        Map<String, Object> result = new HashMap<>();
        result.put("found", false);

        HubReport hubReport = null;
        if (tubeId != null && !tubeId.trim().isEmpty()) {
            hubReport = hubReportMapper.selectLatestByTubeId(tubeId.trim());
        }
        if (hubReport == null && sampleCode != null && !sampleCode.trim().isEmpty()) {
            hubReport = hubReportMapper.selectLatestBySampleCode(sampleCode.trim());
        }

        OrderRowDto order = null;
        if (tubeId != null && !tubeId.trim().isEmpty()) {
            order = reportCodeResolver.resolveByTubeId(tubeId.trim());
        }
        if (order == null && sampleCode != null && !sampleCode.trim().isEmpty()) {
            order = reportCodeResolver.resolveBySampleCode(sampleCode.trim());
        }

        String resolvedPath = null;
        if (hubReport != null && hubReport.getReportPath() != null && !hubReport.getReportPath().trim().isEmpty()) {
            resolvedPath = hubReport.getReportPath().trim();
        } else if (order != null && order.getReportPath() != null && !order.getReportPath().trim().isEmpty()) {
            resolvedPath = order.getReportPath().trim();
        }

        if (resolvedPath != null) {
            result.put("found", true);
            result.put("reportPath", resolvedPath);
            result.put("tubeId", hubReport != null && hubReport.getTubeId() != null ? hubReport.getTubeId() : (order != null ? order.getTubeId() : tubeId));
            result.put("sampleCode", hubReport != null && hubReport.getSampleCode() != null ? hubReport.getSampleCode() : (order != null ? order.getSampleCode() : sampleCode));
            result.put("patientName", hubReport != null && hubReport.getPatientName() != null ? hubReport.getPatientName() : (order != null ? order.getPatientName() : null));
            result.put("agentName", hubReport != null && hubReport.getAgentName() != null ? hubReport.getAgentName() : (order != null ? order.getAgentName() : null));
            result.put("testItem", hubReport != null ? hubReport.getTestItem() : null);
            result.put("reportId", hubReport != null ? hubReport.getReportId() : null);
            result.put("version", hubReport != null ? hubReport.getVersion() : 1);
            result.put("reportStatus", hubReport != null ? hubReport.getReportStatus() : "ISSUED");
            result.put("source", (hubReport != null && hubReport.getReportPath() != null) ? "HUB_REPORT" : "SAMPLELIST");
        } else if (hubReport != null || order != null) {
            result.put("found", false);
            result.put("message", "找到样本记录，但物理报告路径尚未同步或生成");
            result.put("tubeId", hubReport != null ? hubReport.getTubeId() : (order != null ? order.getTubeId() : tubeId));
            result.put("sampleCode", hubReport != null ? hubReport.getSampleCode() : (order != null ? order.getSampleCode() : sampleCode));
            result.put("patientName", hubReport != null ? hubReport.getPatientName() : (order != null ? order.getPatientName() : null));
        } else {
            result.put("found", false);
            result.put("message", "未找到对应的样本记录");
        }

        return result;
    }
}
