package com.fmtsw.controller;


import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;
import com.fmtsw.service.OrderInfoService;
import com.fmtsw.service.OrderExportService;
import com.fmtsw.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


import java.util.List;

@RestController
@RequestMapping("/api/order")
public class OrderController {

    @Autowired
    private OrderInfoService orderInfoService;
    @Autowired
    private OrderExportService orderExportService;
    
    /**
     * 分页查询订单信息列表
     * 
     * @param serviceBillId 服务单ID（可选）
     * @param patientName 患者姓名（可选）
     * @param page 页码（从1开始，默认为1）
     * @param size 每页大小（默认为10）
     * @return 分页结果
     */
    @PreAuthorize("hasAuthority('order:list')")
    @RequestMapping("/listPage")
    public ApiResponse<PageResult<OrderInfoDto>> orderInfoListPage(
            @RequestParam(value = "serviceBillId", required = false) Long serviceBillId,
            @RequestParam(value = "patientName", required = false) String patientName,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        try {
            PageResult<OrderInfoDto> pageResult = orderInfoService.orderInfoListPage(serviceBillId, patientName, page, size);
            return ApiResponse.success(pageResult);
        } catch (Exception e) {
            return ApiResponse.error("分页查询订单信息失败");
        }
    }
    
    /**
     * 导出单个订单详情为Excel
     * 
     * @param serviceBillId 服务单ID
     * @return Excel文件
     */
    @PreAuthorize("hasAuthority('order:export')")
    @GetMapping("/export/single")
    public ResponseEntity<byte[]> exportSingleOrder(@RequestParam("serviceBillId") Long serviceBillId) {
        try {
            return orderExportService.exportSingleOrderToExcel(serviceBillId);
        } catch (Exception e) {
            throw new RuntimeException("导出单个订单失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 批量导出订单详情为Excel
     * 
     * @param serviceBillIds 服务单ID列表（可选，为空时导出全部）
     * @return Excel文件
     */
    @PreAuthorize("hasAuthority('order:export')")
    @PostMapping("/export/batch")
    public ResponseEntity<byte[]> exportBatchOrders(@RequestBody(required = false) List<Long> serviceBillIds) {
        try {
            return orderExportService.exportOrdersToExcel(serviceBillIds);
        } catch (Exception e) {
            throw new RuntimeException("批量导出订单失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 导出全部订单详情为Excel
     * 
     * @return Excel文件
     */
    @PreAuthorize("hasAuthority('order:export')")
    @GetMapping("/export/all")
    public ResponseEntity<byte[]> exportAllOrders() {
        try {
            return orderExportService.exportAllOrdersToExcel();
        } catch (Exception e) {
            throw new RuntimeException("导出全部订单失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 按创建时间范围导出订单详情为Excel
     * 
     * @param yearMonth 年月，格式：yyyy-MM，例如：2024-01（可选，如果提供则导出该月的所有订单）
     * @param startTime 开始时间，格式：yyyy-MM-dd HH:mm:ss（可选，与yearMonth二选一）
     * @param endTime 结束时间，格式：yyyy-MM-dd HH:mm:ss（可选，与yearMonth二选一）
     * @return Excel文件
     */
    @PreAuthorize("hasAuthority('order:export')")
    @GetMapping("/export/byTime")
    public ResponseEntity<byte[]> exportOrdersByTime(
            @RequestParam(value = "yearMonth", required = false) String yearMonth,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime) {
        try {
            java.time.LocalDateTime startDateTime;
            java.time.LocalDateTime endDateTime;
            
            // 如果提供了yearMonth，则按月份查询
            if (yearMonth != null && !yearMonth.trim().isEmpty()) {
                // 解析年月，例如：2024-01
                java.time.YearMonth ym = java.time.YearMonth.parse(yearMonth);
                startDateTime = ym.atDay(1).atStartOfDay();
                endDateTime = ym.atEndOfMonth().atTime(23, 59, 59).plusSeconds(1); // 下个月的第一秒
            } else if (startTime != null && endTime != null) {
                // 如果提供了开始时间和结束时间，则按时间范围查询
                java.time.format.DateTimeFormatter formatter = 
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                startDateTime = java.time.LocalDateTime.parse(startTime, formatter);
                endDateTime = java.time.LocalDateTime.parse(endTime, formatter);
            } else {
                throw new IllegalArgumentException("请提供yearMonth参数（格式：yyyy-MM）或startTime和endTime参数（格式：yyyy-MM-dd HH:mm:ss）");
            }
            
            return orderExportService.exportOrdersByTimeRange(startDateTime, endDateTime);
        } catch (Exception e) {
            throw new RuntimeException("按时间范围导出订单失败: " + e.getMessage(), e);
        }
    }

}
