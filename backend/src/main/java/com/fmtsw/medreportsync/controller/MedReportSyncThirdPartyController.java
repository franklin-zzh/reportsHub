package com.fmtsw.medreportsync.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.PageResult;
import com.fmtsw.medreportsync.dto.MedReportFileDto;
import com.fmtsw.medreportsync.dto.MedReportQueryRequest;
import com.fmtsw.medreportsync.entity.MedHospitalConfig;
import com.fmtsw.medreportsync.service.MedReportService;
import com.fmtsw.medreportsync.service.MedReportSyncAuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * MedReportSync 第三方报告查询接口
 * <p>
 * 供第三方医院调用：请求头携带医院凭证（X-Hospital-Name / X-Access-Key / X-Access-Secret），
 * 按 serviceBillId 和/或订单时间范围查询本医院的报告，返回带限时下载链接的报告列表。
 * 该路径在 SecurityConfig 中放行，鉴权由 {@link MedReportSyncAuthService} 完成，
 * 查询范围强制限定为凭证对应的医院（只能查询自己的订单/报告）。
 * </p>
 * <pre>
 * POST /api/medreportsync/thirdparty/report/query
 * Header: X-Hospital-Name=示例医院, X-Access-Key=demo-access-key, X-Access-Secret=demo-access-secret
 * Body:   { "serviceBillId":"SB20250701001", "startTime":"2025-07-01 00:00:00", "endTime":"2025-07-31 23:59:59" }
 * </pre>
 */
@RestController
@RequestMapping("/api/medreportsync/thirdparty")
@RequiredArgsConstructor
@Slf4j
public class MedReportSyncThirdPartyController {

    private final MedReportSyncAuthService authService;
    private final MedReportService medReportService;

    /**
     * 第三方报告查询
     */
    @PostMapping("/report/query")
    public ApiResponse<PageResult<MedReportFileDto>> queryReports(
            @RequestHeader(value = "X-Hospital-Name", required = false) String hospitalName,
            @RequestHeader(value = "X-Access-Key", required = false) String accessKey,
            @RequestHeader(value = "X-Access-Secret", required = false) String accessSecret,
            @RequestBody(required = false) MedReportQueryRequest request) {
        MedHospitalConfig hospital = authService.authenticate(hospitalName, accessKey, accessSecret);
        MedReportQueryRequest query = request == null ? new MedReportQueryRequest() : request;
        PageResult<MedReportFileDto> result = medReportService.queryReports(hospital.getHospitalId(), query);
        return ApiResponse.success(result);
    }
}
