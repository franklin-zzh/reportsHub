package com.fmtsw.service;

import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;
import com.fmtsw.entity.SampleInfo;

import java.util.List;

/**
 * 统一缓存处理服务接口
 * 整合所有Redis缓存操作，提供统一的缓存管理
 * 
 * @author fmtsw
 * @version 1.0
 * @date 2024-12-18
 */
public interface UnifiedCacheService {
    
    // ==================== 订单相关缓存操作 ====================
    
    /**
     * 缓存订单信息列表
     * 
     * @param cacheKey 缓存键
     * @param orderInfoList 订单信息列表
     */
    void cacheOrderInfoList(String cacheKey, List<OrderInfoDto> orderInfoList);
    
    /**
     * 从缓存获取订单信息列表
     * 
     * @param cacheKey 缓存键
     * @return 订单信息列表，如果缓存不存在返回null
     */
    List<OrderInfoDto> getOrderInfoListFromCache(String cacheKey);
    
    /**
     * 缓存分页结果
     * 
     * @param cacheKey 缓存键
     * @param pageResult 分页结果
     */
    void cachePageResult(String cacheKey, PageResult<OrderInfoDto> pageResult);
    
    /**
     * 从缓存获取分页结果
     * 
     * @param cacheKey 缓存键
     * @return 分页结果，如果缓存不存在返回null
     */
    PageResult<OrderInfoDto> getPageResultFromCache(String cacheKey);
    
    // ==================== 样本相关缓存操作 ====================
    
    /**
     * 缓存单个样本信息
     * 
     * @param sampleInfo 样本信息
     */
    void cacheSampleInfo(SampleInfo sampleInfo);
    
    /**
     * 缓存样本信息列表
     * 
     * @param cacheKey 缓存键
     * @param sampleInfoList 样本信息列表
     */
    void cacheSampleInfoList(String cacheKey, List<SampleInfo> sampleInfoList);
    
    /**
     * 从缓存获取单个样本信息
     * 
     * @param samplerCode 样本编码
     * @return 样本信息
     */
    SampleInfo getSampleInfoFromCache(String samplerCode);
    
    /**
     * 从缓存获取样本信息列表
     * 
     * @param cacheKey 缓存键
     * @return 样本信息列表
     */
    List<SampleInfo> getSampleInfoListFromCache(String cacheKey);
    
    /**
     * 更新样本确认状态缓存
     * 
     * @param samplerCode 样本编码
     * @param confirmed 确认状态
     */
    void updateSampleConfirmedStatus(String samplerCode, Integer confirmed);
    
    // ==================== 统一缓存清理操作 ====================
    
    /**
     * 🔥 核心方法：订单通知后的缓存同步处理
     * 当接收到先声的订单修改通知后，清理相关的所有缓存
     * 
     * @param serviceBillId 服务单ID
     * @param notificationType 通知类型
     */
    void syncCacheAfterOrderNotification(Long serviceBillId, Integer notificationType);
    
    /**
     * 清除特定订单相关的所有缓存（订单+样本）
     * 
     * @param serviceBillId 服务单ID
     */
    void evictOrderRelatedCaches(Long serviceBillId);
    
    /**
     * 清除患者相关的所有缓存
     * 
     * @param patientName 患者姓名
     */
    void evictPatientRelatedCaches(String patientName);
    
    /**
     * 清除样本相关缓存
     * 
     * @param serviceBillId 服务单ID
     */
    void evictSampleCaches(Long serviceBillId);
    
    /**
     * 清除指定样本缓存
     * 
     * @param samplerCode 样本编码
     */
    void evictSampleCache(String samplerCode);
    
    /**
     * 强制清理所有订单和样本相关缓存
     * 当数据发生重大变更时使用
     */
    void evictAllRelatedCaches();
    
    /**
     * 强制清理所有分页缓存
     * 当数据发生重大变更时使用，确保分页缓存完全清空
     */
    void evictAllPageCaches();
    
    // ==================== 缓存键生成方法 ====================
    
    /**
     * 生成订单信息列表缓存键
     * 
     * @param serviceBillId 服务单ID
     * @param patientName 患者姓名
     * @return 缓存键
     */
    String generateOrderInfoListCacheKey(Long serviceBillId, String patientName);
    
    /**
     * 生成分页查询缓存键
     * 
     * @param serviceBillId 服务单ID
     * @param patientName 患者姓名
     * @param page 页码
     * @param size 每页大小
     * @return 缓存键
     */
    String generatePageCacheKey(Long serviceBillId, String patientName, int page, int size);
    
    /**
     * 生成样本信息缓存键
     * 
     * @param samplerCode 样本编码
     * @return 缓存键
     */
    String generateSampleInfoCacheKey(String samplerCode);
    
    /**
     * 生成服务单样本列表缓存键
     * 
     * @param serviceBillId 服务单ID
     * @return 缓存键
     */
    String generateServiceBillSamplesCacheKey(Long serviceBillId);
}
