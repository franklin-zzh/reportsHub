package com.fmtsw.service;

import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;

import java.util.List;

public interface OrderInfoService {

    // 单参数 orderInfoList 方法已移除 - 使用双参数方法或分页方法替代
    
    /**
     * 多条件查询订单信息列表
     * 
     * @param serviceBillId 服务单ID，为null时忽略此条件
     * @param patientName 患者姓名，为null或空字符串时忽略此条件
     * @return 订单信息列表
     */
    List<OrderInfoDto> orderInfoList(Long serviceBillId, String patientName);
    
    /**
     * 分页查询订单信息列表
     * 
     * @param serviceBillId 服务单ID，为null时忽略此条件
     * @param patientName 患者姓名，为null或空字符串时忽略此条件
     * @param page 页码（从1开始）
     * @param size 每页大小
     * @return 分页结果
     */
    PageResult<OrderInfoDto> orderInfoListPage(Long serviceBillId, String patientName, int page, int size);
    
    /**
     * 订单信息更新后清除相关缓存
     * 当订单信息发生变更时调用此方法清除相关缓存
     * 
     * @param serviceBillId 服务单ID
     */
    void evictOrderCachesAfterUpdate(Long serviceBillId);
    
    /**
     * 患者信息更新后清除相关缓存
     * 当患者姓名发生变更时调用此方法清除相关缓存
     * 
     * @param patientName 患者姓名
     */
    void evictPatientCachesAfterUpdate(String patientName);
    
    /**
     * 批量数据更新后清除所有订单缓存
     * 当进行批量操作或不确定影响范围时调用此方法
     */
    void evictAllOrderCachesAfterBatchUpdate();
}
