package com.fmtsw.medreportsync.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.PageResult;
import com.fmtsw.medreportsync.dto.MedHospitalConfigRequest;
import com.fmtsw.medreportsync.dto.MedReportFileDto;
import com.fmtsw.medreportsync.dto.MedReportQueryRequest;
import com.fmtsw.medreportsync.entity.MedHospitalConfig;
import com.fmtsw.medreportsync.service.MedHospitalConfigService;
import com.fmtsw.medreportsync.service.MedReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * MedReportSync 管理端接口（需登录 + 对应权限）
 * <p>
 * 报告管理：上传 / 更新 / 删除 / 按医院查询全部报告
 * 医院管理：第三方医院配置 CRUD（accessKey/accessSecret 签发）
 * </p>
 */
@RestController
@RequestMapping("/api/medreportsync/manage")
@RequiredArgsConstructor
@Slf4j
public class MedReportSyncManageController {

    private final MedReportService medReportService;
    private final MedHospitalConfigService hospitalConfigService;

    /**
     * 分页查询报告（hospitalId 必填）
     */
    @PreAuthorize("hasAuthority('medreport:list')")
    @GetMapping("/reports")
    public ApiResponse<PageResult<MedReportFileDto>> listReports(MedReportQueryRequest request) {
        return ApiResponse.success(medReportService.queryReports(request.getHospitalId(), request));
    }

    /**
     * 上传报告（multipart：hospitalId、serviceBillId、file）
     */
    @PreAuthorize("hasAuthority('medreport:upload')")
    @PostMapping("/reports")
    public ApiResponse<MedReportFileDto> uploadReport(
            @RequestParam("hospitalId") String hospitalId,
            @RequestParam("serviceBillId") String serviceBillId,
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.success(medReportService.uploadReport(hospitalId, serviceBillId, file));
    }

    /**
     * 更新报告（multipart：file；替换该记录对应的 PDF）
     */
    @PreAuthorize("hasAuthority('medreport:update')")
    @PutMapping("/reports/{id}")
    public ApiResponse<MedReportFileDto> updateReport(@PathVariable("id") Long id,
                                                      @RequestParam("file") MultipartFile file) {
        return ApiResponse.success(medReportService.updateReport(id, file));
    }

    /**
     * 删除报告
     */
    @PreAuthorize("hasAuthority('medreport:delete')")
    @DeleteMapping("/reports/{id}")
    public ApiResponse<Void> deleteReport(@PathVariable("id") Long id) {
        medReportService.deleteReport(id);
        return ApiResponse.success();
    }

    /**
     * 医院配置列表
     */
    @PreAuthorize("hasAuthority('medreport:hospital:manage')")
    @GetMapping("/hospitals")
    public ApiResponse<List<MedHospitalConfig>> listHospitals() {
        return ApiResponse.success(hospitalConfigService.list());
    }

    /**
     * 新增医院
     */
    @PreAuthorize("hasAuthority('medreport:hospital:manage')")
    @PostMapping("/hospitals")
    public ApiResponse<MedHospitalConfig> createHospital(@Valid @RequestBody MedHospitalConfigRequest request) {
        return ApiResponse.success(hospitalConfigService.create(request));
    }

    /**
     * 更新医院
     */
    @PreAuthorize("hasAuthority('medreport:hospital:manage')")
    @PutMapping("/hospitals")
    public ApiResponse<MedHospitalConfig> updateHospital(@Valid @RequestBody MedHospitalConfigRequest request) {
        return ApiResponse.success(hospitalConfigService.update(request));
    }

    /**
     * 删除医院（该医院已有报告记录时拒绝）
     */
    @PreAuthorize("hasAuthority('medreport:hospital:manage')")
    @DeleteMapping("/hospitals/{id}")
    public ApiResponse<Void> deleteHospital(@PathVariable("id") Long id) {
        hospitalConfigService.delete(id);
        return ApiResponse.success();
    }
}
