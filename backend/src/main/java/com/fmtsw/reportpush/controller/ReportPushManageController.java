package com.fmtsw.reportpush.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.PageResult;
import com.fmtsw.reportpush.dto.BatchItemResult;
import com.fmtsw.reportpush.dto.BatchUploadPushRequest;
import com.fmtsw.reportpush.dto.ConfirmUploadRequest;
import com.fmtsw.reportpush.dto.HospitalRequest;
import com.fmtsw.reportpush.dto.IndexStatusDto;
import com.fmtsw.reportpush.dto.OrderQuery;
import com.fmtsw.reportpush.dto.OrderRowDto;
import com.fmtsw.reportpush.dto.UserOrgBindingRequest;
import com.fmtsw.reportpush.dto.UserOrgDto;
import com.fmtsw.reportpush.entity.ReportHospital;
import com.fmtsw.reportpush.service.ReportPushOrgService;
import com.fmtsw.reportpush.service.ReportPushService;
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

import java.util.List;

/**
 * ReportPush 报告推送管理端接口（需登录 + 对应权限）
 * <p>
 * 订单列表/机构销售下拉（reportpush:list）、确认上传（reportpush:upload）、
 * 推送/重推（reportpush:push）、删除（reportpush:delete）、机构绑定管理（reportpush:org:manage）
 * </p>
 */
@RestController
@RequestMapping("/api/reportpush/manage")
@RequiredArgsConstructor
@Slf4j
public class ReportPushManageController {

    private final ReportPushService reportPushService;
    private final ReportPushOrgService reportPushOrgService;

    /**
     * 条件分页查询订单（回填推送状态 + 本地报告文件检测）
     */
    @PreAuthorize("hasAuthority('reportpush:list')")
    @GetMapping("/orders")
    public ApiResponse<PageResult<OrderRowDto>> listOrders(OrderQuery query) {
        return ApiResponse.success(reportPushService.listOrders(query));
    }

    /**
     * 机构列表（筛选下拉；销售仅返回绑定机构）
     */
    @PreAuthorize("hasAuthority('reportpush:list')")
    @GetMapping("/agents")
    public ApiResponse<List<String>> listAgents() {
        return ApiResponse.success(reportPushService.listAgents());
    }

    /**
     * 销售列表（筛选下拉，可按机构过滤）
     */
    @PreAuthorize("hasAuthority('reportpush:list')")
    @GetMapping("/sellers")
    public ApiResponse<List<String>> listSellers(@RequestParam(value = "agentName", required = false) String agentName) {
        return ApiResponse.success(reportPushService.listSellers(agentName));
    }

    /**
     * 确认上传：从服务器报告目录读取报告 → 上传 RustFS → 状态置「已上传」
     */
    @PreAuthorize("hasAuthority('reportpush:upload')")
    @PostMapping("/orders/{sampleCode}/upload")
    public ApiResponse<OrderRowDto> confirmUpload(@PathVariable("sampleCode") String sampleCode,
                                                  @Valid @RequestBody(required = false) ConfirmUploadRequest request) {
        String fileName = request != null ? request.getFileName() : null;
        return ApiResponse.success(reportPushService.confirmUpload(sampleCode, fileName));
    }

    /**
     * 推送报告到医院接口（失败可重推）
     */
    @PreAuthorize("hasAuthority('reportpush:push')")
    @PostMapping("/orders/{sampleCode}/push")
    public ApiResponse<OrderRowDto> push(@PathVariable("sampleCode") String sampleCode) {
        return ApiResponse.success(reportPushService.push(sampleCode));
    }

    /**
     * 扫描报告文件并重建索引（采样编码+姓名双重校验的匹配基础）
     */
    @PreAuthorize("hasAuthority('reportpush:list')")
    @PostMapping("/scan")
    public ApiResponse<IndexStatusDto> scanReports() {
        return ApiResponse.success(reportPushService.scanReports());
    }

    /**
     * 报告文件索引状态（不触发扫描）
     */
    @PreAuthorize("hasAuthority('reportpush:list')")
    @GetMapping("/index/status")
    public ApiResponse<IndexStatusDto> indexStatus() {
        return ApiResponse.success(reportPushService.indexStatus());
    }

    /**
     * 一键批量上传并推送：为勾选的订单智能匹配报告 → 上传 RustFS → 推送给医院
     */
    @PreAuthorize("hasAuthority('reportpush:upload') and hasAuthority('reportpush:push')")
    @PostMapping("/orders/batch/upload-push")
    public ApiResponse<List<BatchItemResult>> batchUploadPush(@Valid @RequestBody BatchUploadPushRequest request) {
        return ApiResponse.success(reportPushService.batchUploadAndPush(request.getSampleCodes()));
    }

    /**
     * 删除报告（记录 + RustFS 对象），状态回到「未上传」
     */
    @PreAuthorize("hasAuthority('reportpush:delete')")
    @DeleteMapping("/orders/{sampleCode}")
    public ApiResponse<Void> delete(@PathVariable("sampleCode") String sampleCode) {
        reportPushService.delete(sampleCode);
        return ApiResponse.success();
    }

    // ==================== 机构绑定管理（超管） ====================

    /**
     * 销售用户↔机构绑定列表
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @GetMapping("/org-bindings")
    public ApiResponse<List<UserOrgDto>> listBindings() {
        return ApiResponse.success(reportPushOrgService.listBindings());
    }

    /**
     * 新增绑定
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @PostMapping("/org-bindings")
    public ApiResponse<Void> addBinding(@Valid @RequestBody UserOrgBindingRequest request) {
        reportPushOrgService.addBinding(request.getUserId(), request.getAgentName());
        return ApiResponse.success();
    }

    /**
     * 删除绑定
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @DeleteMapping("/org-bindings")
    public ApiResponse<Void> removeBinding(@RequestParam("userId") Long userId,
                                           @RequestParam("agentName") String agentName) {
        reportPushOrgService.removeBinding(userId, agentName);
        return ApiResponse.success();
    }

    // ==================== 机构-医院编号映射管理（超管） ====================

    /**
     * 医院编号映射列表
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @GetMapping("/hospitals")
    public ApiResponse<List<ReportHospital>> listHospitals() {
        return ApiResponse.success(reportPushOrgService.listHospitals());
    }

    /**
     * 新增医院编号映射
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @PostMapping("/hospitals")
    public ApiResponse<Void> addHospital(@Valid @RequestBody HospitalRequest request) {
        reportPushOrgService.addHospital(request.getHospitalId(), request.getAgentName(), request.getRemark());
        return ApiResponse.success();
    }

    /**
     * 更新医院编号映射
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @PutMapping("/hospitals")
    public ApiResponse<Void> updateHospital(@Valid @RequestBody HospitalRequest request) {
        reportPushOrgService.updateHospital(request.getId(), request.getHospitalId(), request.getAgentName(), request.getRemark());
        return ApiResponse.success();
    }

    /**
     * 删除医院编号映射
     */
    @PreAuthorize("hasAuthority('reportpush:org:manage')")
    @DeleteMapping("/hospitals/{id}")
    public ApiResponse<Void> removeHospital(@PathVariable("id") Long id) {
        reportPushOrgService.removeHospital(id);
        return ApiResponse.success();
    }
}
