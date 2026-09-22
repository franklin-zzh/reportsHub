package com.fmtsw.reporthub.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.PageResult;
import com.fmtsw.reporthub.dto.HospitalConfigDto;
import com.fmtsw.reporthub.dto.ReportHubQueryDto;
import com.fmtsw.reporthub.dto.ReportRowDto;
import com.fmtsw.reporthub.entity.HubDeliveryAttempt;
import com.fmtsw.reporthub.entity.HubHospitalConfig;
import com.fmtsw.reporthub.service.ReportHubDispatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * ReportHub 管理后台控制器 (需登录)
 */
@RestController
@RequestMapping("/api/reporthub/manage")
@RequiredArgsConstructor
@Slf4j
public class ReportHubManageController {

    private final ReportHubDispatchService dispatchService;

    /**
     * 报告分发展板分页查询
     */
    @PreAuthorize("hasAnyAuthority('reportpush:list', 'ROLE_ADMIN', 'ROLE_BIOINFO', 'ROLE_SALES')")
    @GetMapping("/reports")
    public ApiResponse<PageResult<ReportRowDto>> listReports(ReportHubQueryDto query) {
        return ApiResponse.success(dispatchService.queryReportRows(query));
    }

    /**
     * 手动单条重新触发分发
     */
    @PreAuthorize("hasAnyAuthority('reportpush:push', 'ROLE_ADMIN', 'ROLE_BIOINFO')")
    @PostMapping("/reports/{targetId}/retry")
    public ApiResponse<Void> retryDispatch(@PathVariable("targetId") Long targetId) {
        boolean ok = dispatchService.retryDispatch(targetId);
        return ok ? ApiResponse.success() : ApiResponse.error("重试投递失败");
    }

    /**
     * 手动批量重新触发分发
     */
    @PreAuthorize("hasAnyAuthority('reportpush:push', 'ROLE_ADMIN', 'ROLE_BIOINFO')")
    @PostMapping("/reports/batch-retry")
    public ApiResponse<Integer> batchRetryDispatch(@RequestBody List<Long> targetIds) {
        int count = dispatchService.batchRetryTargets(targetIds);
        return ApiResponse.success(count);
    }

    /**
     * 每日对账汇总统计
     */
    @PreAuthorize("hasAnyAuthority('reportpush:list', 'ROLE_ADMIN', 'ROLE_BIOINFO', 'ROLE_SALES')")
    @GetMapping("/reconciliation/summary")
    public ApiResponse<List<com.fmtsw.reporthub.dto.ReconciliationSummaryDto>> getReconciliationSummary(
            @org.springframework.web.bind.annotation.RequestParam(value = "date", required = false) String date,
            @org.springframework.web.bind.annotation.RequestParam(value = "hospitalId", required = false) String hospitalId) {
        return ApiResponse.success(dispatchService.getReconciliationSummary(date, hospitalId));
    }

    /**
     * 每日对账明细列表
     */
    @PreAuthorize("hasAnyAuthority('reportpush:list', 'ROLE_ADMIN', 'ROLE_BIOINFO', 'ROLE_SALES')")
    @GetMapping("/reconciliation/details")
    public ApiResponse<List<ReportRowDto>> getReconciliationDetails(
            @org.springframework.web.bind.annotation.RequestParam(value = "date", required = false) String date,
            @org.springframework.web.bind.annotation.RequestParam(value = "hospitalId", required = false) String hospitalId,
            @org.springframework.web.bind.annotation.RequestParam(value = "deliveryStatus", required = false) String deliveryStatus) {
        return ApiResponse.success(dispatchService.getReconciliationDetails(date, hospitalId, deliveryStatus));
    }

    /**
     * 对账中心：一键批量重试指定日期异常分发
     */
    @PreAuthorize("hasAnyAuthority('reportpush:push', 'ROLE_ADMIN', 'ROLE_BIOINFO')")
    @PostMapping("/reconciliation/batch-retry")
    public ApiResponse<Integer> batchRetryReconciliation(
            @org.springframework.web.bind.annotation.RequestParam("date") String date,
            @org.springframework.web.bind.annotation.RequestParam(value = "hospitalId", required = false) String hospitalId) {
        int count = dispatchService.batchRetryReconciliation(date, hospitalId);
        return ApiResponse.success(count);
    }

    /**
     * 查看单次投递尝试的全部请求/响应流水
     */
    @PreAuthorize("hasAnyAuthority('reportpush:list', 'ROLE_ADMIN', 'ROLE_BIOINFO')")
    @GetMapping("/reports/{targetId}/attempts")
    public ApiResponse<List<HubDeliveryAttempt>> getAttempts(@PathVariable("targetId") Long targetId) {
        return ApiResponse.success(dispatchService.getDeliveryAttempts(targetId));
    }

    /**
     * 医院策略档案列表
     */
    @PreAuthorize("hasAnyAuthority('reportpush:org:manage', 'ROLE_ADMIN')")
    @GetMapping("/hospitals")
    public ApiResponse<List<HubHospitalConfig>> listHospitals() {
        return ApiResponse.success(dispatchService.listHospitalConfigs());
    }

    /**
     * 新增或更新医院策略配置
     */
    @PreAuthorize("hasAnyAuthority('reportpush:org:manage', 'ROLE_ADMIN')")
    @PostMapping("/hospitals")
    public ApiResponse<Void> saveHospital(@Valid @RequestBody HospitalConfigDto dto) {
        dispatchService.saveHospitalConfig(dto);
        return ApiResponse.success();
    }

    /**
     * 删除医院策略配置
     */
    @PreAuthorize("hasAnyAuthority('reportpush:org:manage', 'ROLE_ADMIN')")
    @DeleteMapping("/hospitals/{id}")
    public ApiResponse<Void> deleteHospital(@PathVariable("id") Long id) {
        dispatchService.deleteHospitalConfig(id);
        return ApiResponse.success();
    }
}
