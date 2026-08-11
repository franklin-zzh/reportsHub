package com.fmtsw.service;

import org.springframework.http.ResponseEntity;

import java.util.List;

/**
 * 订单导出服务接口
 */
public interface OrderExportService {
    
    /**
     * 导出单个订单为Excel文件
     * 
     * @param serviceBillId 服务单ID
     * @return Excel文件响应
     */
    ResponseEntity<byte[]> exportSingleOrderToExcel(Long serviceBillId);
    
    /**
     * 批量导出订单为Excel文件
     * 
     * @param serviceBillIds 服务单ID列表，为空时导出全部订单
     * @return Excel文件响应
     */
    ResponseEntity<byte[]> exportOrdersToExcel(List<Long> serviceBillIds);
    
    /**
     * 导出全部订单为Excel文件
     * 
     * @return Excel文件响应
     */
    ResponseEntity<byte[]> exportAllOrdersToExcel();
    
    /**
     * 按创建时间范围导出订单为Excel文件
     * 
     * @param startTime 开始时间（包含）
     * @param endTime 结束时间（不包含）
     * @return Excel文件响应
     */
    ResponseEntity<byte[]> exportOrdersByTimeRange(java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);
}
