package com.fmtsw.service.impl;

import com.fmtsw.constant.NotificationType;
import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;
import com.fmtsw.entity.SampleInfo;
import com.fmtsw.service.UnifiedCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 统一缓存处理服务实现类
 * 整合所有Redis缓存操作，提供统一的缓存管理
 * 
 * @author fmtsw
 * @version 1.0
 * @date 2024-12-18
 */
@Service
@Slf4j
public class UnifiedCacheServiceImpl implements UnifiedCacheService {
    
    // 订单缓存相关常量
    private static final String ORDER_CACHE_PREFIX = "order_info:";
    private static final String LIST_CACHE_PREFIX = "order_info:list:";
    private static final String PAGE_CACHE_PREFIX = "order_info:page:";
    private static final String ALL_CACHE_KEY = "order_info:all";
    
    // 样本缓存相关常量
    private static final String SAMPLE_CACHE_PREFIX = "sample_info:";
    private static final String SERVICE_BILL_SAMPLES_PREFIX = "service_bill_samples:";
    
    // 缓存过期时间
    private static final long ORDER_CACHE_EXPIRE_MINUTES = 30;
    private static final long SAMPLE_CACHE_EXPIRE_HOURS = 24;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    // 缓存操作锁，防止并发问题
    private final ConcurrentHashMap<String, ReentrantLock> cacheLocks = new ConcurrentHashMap<>();
    
    /**
     * 获取缓存操作锁
     * @param lockKey 锁的键
     * @return 锁对象
     */
    private ReentrantLock getCacheLock(String lockKey) {
        return cacheLocks.computeIfAbsent(lockKey, k -> new ReentrantLock());
    }
    
    /**
     * 检查订单数据是否足够新鲜（5分钟内的数据）
     * @param orderInfoList 订单信息列表
     * @return 是否新鲜
     */
    private boolean isOrderDataFresh(List<OrderInfoDto> orderInfoList) {
        if (orderInfoList == null || orderInfoList.isEmpty()) {
            return true;
        }
        
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime fiveMinutesAgo = now.minusMinutes(5);
            
            for (OrderInfoDto order : orderInfoList) {
                if (order.getUpdatedAt() != null) {
                    // 解析更新时间字符串
                    LocalDateTime updatedAt = LocalDateTime.parse(
                        order.getUpdatedAt(), 
                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    );
                    
                    // 如果有任何数据超过5分钟，认为不够新鲜
                    if (updatedAt.isBefore(fiveMinutesAgo)) {
                        log.debug("发现过期数据，订单ID: {}, 更新时间: {}, 当前时间: {}", 
                                order.getServiceBillId(), order.getUpdatedAt(), now);
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("检查数据新鲜度失败，默认允许缓存", e);
            return true;
        }
    }
    
    // ==================== 订单相关缓存操作 ====================
    
    @Override
    public void cacheOrderInfoList(String cacheKey, List<OrderInfoDto> orderInfoList) {
        if (orderInfoList == null) {
            return;
        }
        
        String lockKey = "cache_write_" + cacheKey.hashCode();
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            // 双重检查：先检查缓存是否已存在，避免重复写入
            Object existingCache = redisTemplate.opsForValue().get(cacheKey);
            if (existingCache == null) {
                // 数据一致性检查：确保不会缓存过期数据
                if (isOrderDataFresh(orderInfoList)) {
                    // 添加缓存过期时间，防止脏数据长期存在
                    redisTemplate.opsForValue().set(cacheKey, orderInfoList, java.time.Duration.ofMinutes(ORDER_CACHE_EXPIRE_MINUTES));
                    log.debug("缓存订单信息列表成功，cacheKey: {}, size: {}, TTL: {}分钟", cacheKey, orderInfoList.size(), ORDER_CACHE_EXPIRE_MINUTES);
                } else {
                    log.warn("数据不够新鲜，跳过缓存写入，cacheKey: {}", cacheKey);
                }
            } else {
                log.debug("缓存已存在，跳过写入，cacheKey: {}", cacheKey);
            }
        } catch (Exception e) {
            log.error("缓存订单信息列表失败，cacheKey: {}", cacheKey, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public List<OrderInfoDto> getOrderInfoListFromCache(String cacheKey) {
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                List<OrderInfoDto> result = (List<OrderInfoDto>) cached;
                log.debug("从缓存获取订单信息列表成功，cacheKey: {}, size: {}", cacheKey, result.size());
                return result;
            }
        } catch (Exception e) {
            log.error("从缓存获取订单信息列表失败，cacheKey: {}", cacheKey, e);
        }
        return null;
    }
    
    @Override
    public void cachePageResult(String cacheKey, PageResult<OrderInfoDto> pageResult) {
        if (pageResult == null) {
            return;
        }
        
        String lockKey = "cache_write_" + cacheKey.hashCode();
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            // 双重检查：先检查缓存是否已存在，避免重复写入
            Object existingCache = redisTemplate.opsForValue().get(cacheKey);
            if (existingCache == null) {
                // 添加缓存过期时间，防止脏数据长期存在
                redisTemplate.opsForValue().set(cacheKey, pageResult, java.time.Duration.ofMinutes(ORDER_CACHE_EXPIRE_MINUTES));
                log.debug("缓存分页结果成功，cacheKey: {}, total: {}, TTL: {}分钟", cacheKey, pageResult.getTotal(), ORDER_CACHE_EXPIRE_MINUTES);
            } else {
                log.debug("缓存已存在，跳过写入，cacheKey: {}", cacheKey);
            }
        } catch (Exception e) {
            log.error("缓存分页结果失败，cacheKey: {}", cacheKey, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public PageResult<OrderInfoDto> getPageResultFromCache(String cacheKey) {
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                PageResult<OrderInfoDto> result = (PageResult<OrderInfoDto>) cached;
                log.debug("从缓存获取分页结果成功，cacheKey: {}, total: {}", cacheKey, result.getTotal());
                return result;
            }
        } catch (Exception e) {
            log.error("从缓存获取分页结果失败，cacheKey: {}", cacheKey, e);
        }
        return null;
    }
    
    // ==================== 样本相关缓存操作 ====================
    
    @Override
    public void cacheSampleInfo(SampleInfo sampleInfo) {
        try {
            if (sampleInfo != null && sampleInfo.getSamplerCode() != null) {
                String cacheKey = generateSampleInfoCacheKey(sampleInfo.getSamplerCode());
                redisTemplate.opsForValue().set(cacheKey, sampleInfo, SAMPLE_CACHE_EXPIRE_HOURS, TimeUnit.HOURS);
                log.debug("缓存样本信息成功，samplerCode: {}", sampleInfo.getSamplerCode());
            }
        } catch (Exception e) {
            log.error("缓存样本信息失败，samplerCode: {}", 
                     sampleInfo != null ? sampleInfo.getSamplerCode() : "null", e);
        }
    }
    
    @Override
    public void cacheSampleInfoList(String cacheKey, List<SampleInfo> sampleInfoList) {
        try {
            if (sampleInfoList != null && !sampleInfoList.isEmpty()) {
                redisTemplate.opsForValue().set(cacheKey, sampleInfoList, SAMPLE_CACHE_EXPIRE_HOURS, TimeUnit.HOURS);
                log.debug("缓存样本信息列表成功，cacheKey: {}, size: {}", cacheKey, sampleInfoList.size());
            }
        } catch (Exception e) {
            log.error("缓存样本信息列表失败，cacheKey: {}", cacheKey, e);
        }
    }
    
    @Override
    public SampleInfo getSampleInfoFromCache(String samplerCode) {
        try {
            if (samplerCode != null) {
                String cacheKey = generateSampleInfoCacheKey(samplerCode);
                Object cached = redisTemplate.opsForValue().get(cacheKey);
                if (cached != null) {
                    SampleInfo result = (SampleInfo) cached;
                    log.debug("从缓存获取样本信息成功，samplerCode: {}", samplerCode);
                    return result;
                }
            }
        } catch (Exception e) {
            log.error("从缓存获取样本信息失败，samplerCode: {}", samplerCode, e);
        }
        return null;
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public List<SampleInfo> getSampleInfoListFromCache(String cacheKey) {
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                List<SampleInfo> result = (List<SampleInfo>) cached;
                log.debug("从缓存获取样本信息列表成功，cacheKey: {}, size: {}", cacheKey, result.size());
                return result;
            }
        } catch (Exception e) {
            log.error("从缓存获取样本信息列表失败，cacheKey: {}", cacheKey, e);
        }
        return null;
    }
    
    @Override
    public void updateSampleConfirmedStatus(String samplerCode, Integer confirmed) {
        try {
            if (samplerCode != null) {
                String cacheKey = generateSampleInfoCacheKey(samplerCode);
                SampleInfo cachedSample = getSampleInfoFromCache(samplerCode);
                if (cachedSample != null) {
                    // 更新确认状态和接收时间
                    cachedSample.setConfirmed(confirmed);
                    cachedSample.setSampleReceiveTime(LocalDateTime.now());
                    // 重新缓存更新后的数据
                    redisTemplate.opsForValue().set(cacheKey, cachedSample, SAMPLE_CACHE_EXPIRE_HOURS, TimeUnit.HOURS);
                    log.debug("更新样本确认状态缓存成功，samplerCode: {}, confirmed: {}", samplerCode, confirmed);
                }
            }
        } catch (Exception e) {
            log.error("更新样本确认状态缓存失败，samplerCode: {}, confirmed: {}", samplerCode, confirmed, e);
        }
    }
    
    // ==================== 统一缓存清理操作 ====================
    
    /**
     * 🔥 核心方法：订单通知后的缓存同步处理
     * 当接收到先声的订单修改通知后，清理相关的所有缓存
     */
    @Override
    public void syncCacheAfterOrderNotification(Long serviceBillId, Integer notificationType) {
        if (serviceBillId == null || notificationType == null) {
            log.warn("订单通知缓存同步参数无效: serviceBillId={}, notificationType={}", serviceBillId, notificationType);
            return;
        }
        
        String lockKey = "sync_cache_" + serviceBillId + "_" + notificationType;
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            String typeDesc = NotificationType.getTypeDescription(notificationType);
            log.info("开始订单通知后的缓存同步处理: serviceBillId={}, notificationType={} ({})", 
                    serviceBillId, notificationType, typeDesc);
            
            // 根据不同的通知类型执行不同的缓存清理策略
            switch (notificationType) {
                case 1: // 订单创建通知
                    handleOrderCreateNotification(serviceBillId);
                    break;
                case 2: // 订单修改通知
                    handleOrderUpdateNotification(serviceBillId);
                    break;
                case 3: // 订单取消通知
                    handleOrderCancelNotification(serviceBillId);
                    break;
                case 4: // 样本状态变更通知
                    handleSampleStatusChangeNotification(serviceBillId);
                    break;
                case 5: // 报告状态变更通知
                    handleReportStatusChangeNotification(serviceBillId);
                    break;
                default:
                    // 未知通知类型，执行全面的缓存清理
                    log.warn("未知的通知类型，执行全面缓存清理: serviceBillId={}, notificationType={}", 
                            serviceBillId, notificationType);
                    evictOrderRelatedCaches(serviceBillId);
                    break;
            }
            
            log.info("订单通知后的缓存同步处理完成: serviceBillId={}, notificationType={} ({})", 
                    serviceBillId, notificationType, typeDesc);
            
        } catch (Exception e) {
            log.error("订单通知后的缓存同步处理失败: serviceBillId={}, notificationType={}", 
                    serviceBillId, notificationType, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    /**
     * 处理订单创建通知的缓存同步
     */
    private void handleOrderCreateNotification(Long serviceBillId) {
        log.debug("处理订单创建通知的缓存同步: serviceBillId={}", serviceBillId);
        
        // 订单创建时，主要影响列表查询和分页查询的缓存
        // 清除所有可能包含新订单的查询缓存
        evictAllPageCaches();
        
        // 清除通用查询缓存（无条件查询的结果）
        evictAllOrderCaches();
    }
    
    /**
     * 处理订单修改通知的缓存同步
     */
    private void handleOrderUpdateNotification(Long serviceBillId) {
        log.debug("处理订单修改通知的缓存同步: serviceBillId={}", serviceBillId);
        
        // 订单修改时，需要清除该订单相关的所有缓存
        evictOrderRelatedCaches(serviceBillId);
        
        // 同时清除可能包含该订单的通用查询缓存
        evictAllPageCaches();
    }
    
    /**
     * 处理订单取消通知的缓存同步
     */
    private void handleOrderCancelNotification(Long serviceBillId) {
        log.debug("处理订单取消通知的缓存同步: serviceBillId={}", serviceBillId);
        
        // 订单取消时，需要清除该订单相关的所有缓存
        evictOrderRelatedCaches(serviceBillId);
        
        // 清除所有分页缓存，因为订单状态变更会影响列表显示
        evictAllPageCaches();
    }
    
    /**
     * 处理样本状态变更通知的缓存同步
     */
    private void handleSampleStatusChangeNotification(Long serviceBillId) {
        log.debug("处理样本状态变更通知的缓存同步: serviceBillId={}", serviceBillId);
        
        // 样本状态变更时，主要清除样本相关缓存
        evictSampleCaches(serviceBillId);
        
        // 同时清除订单相关缓存，因为订单详情可能包含样本信息
        evictOrderCaches(serviceBillId);
    }
    
    /**
     * 处理报告状态变更通知的缓存同步
     */
    private void handleReportStatusChangeNotification(Long serviceBillId) {
        log.debug("处理报告状态变更通知的缓存同步: serviceBillId={}", serviceBillId);
        
        // 报告状态变更时，主要影响订单状态显示
        evictOrderCaches(serviceBillId);
        
        // 清除分页缓存，因为报告状态会影响订单列表的显示
        evictAllPageCaches();
    }
    
    @Override
    public void evictOrderRelatedCaches(Long serviceBillId) {
        if (serviceBillId == null) {
            return;
        }
        
        String lockKey = "evict_order_related_" + serviceBillId;
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            log.info("开始清除订单相关的所有缓存: serviceBillId={}", serviceBillId);
            
            // 清除订单缓存
            evictOrderCaches(serviceBillId);
            
            // 清除样本缓存
            evictSampleCaches(serviceBillId);
            
            log.info("清除订单相关的所有缓存完成: serviceBillId={}", serviceBillId);
            
        } catch (Exception e) {
            log.error("清除订单相关缓存失败: serviceBillId={}", serviceBillId, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    @Override
    public void evictPatientRelatedCaches(String patientName) {
        if (patientName == null || patientName.trim().isEmpty()) {
            return;
        }
        
        String lockKey = "evict_patient_related_" + patientName.hashCode();
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            log.info("开始清除患者相关的所有缓存: patientName={}", patientName);
            
            // 清除订单缓存
            evictPatientOrderCaches(patientName);
            
            // 患者相关的样本缓存清理（通过模式匹配）
            clearPatientSampleCaches(patientName);
            
            log.info("清除患者相关的所有缓存完成: patientName={}", patientName);
            
        } catch (Exception e) {
            log.error("清除患者相关缓存失败: patientName={}", patientName, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    /**
     * 清除患者相关的样本缓存
     */
    private void clearPatientSampleCaches(String patientName) {
        try {
            // 这里可以根据业务逻辑来清除患者相关的样本缓存
            // 由于样本缓存主要以样本编码为键，如果需要按患者清除，需要额外的索引或模式匹配
            log.debug("清除患者样本缓存: patientName={}", patientName);
            
            // 如果有患者-样本的关联索引，可以在这里实现具体的清除逻辑
            // 目前先记录日志，具体实现可以根据业务需求调整
            
        } catch (Exception e) {
            log.error("清除患者样本缓存失败: patientName={}", patientName, e);
        }
    }
    
    /**
     * 清除订单缓存
     */
    private void evictOrderCaches(Long serviceBillId) {
        if (serviceBillId == null) {
            return;
        }
        
        String lockKey = "evict_order_" + serviceBillId;
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            // 清除列表缓存：order_info:list:id_serviceBillId_*
            String listPattern = LIST_CACHE_PREFIX + "id_" + serviceBillId + "_*";
            Set<String> listKeys = redisTemplate.keys(listPattern);
            if (listKeys != null && !listKeys.isEmpty()) {
                redisTemplate.delete(listKeys);
                log.debug("清除订单列表缓存，serviceBillId: {}, 清除数量: {}", serviceBillId, listKeys.size());
            }
            
            // 清除分页缓存：order_info:page:id_serviceBillId_*
            String pagePattern = PAGE_CACHE_PREFIX + "id_" + serviceBillId + "_*";
            Set<String> pageKeys = redisTemplate.keys(pagePattern);
            if (pageKeys != null && !pageKeys.isEmpty()) {
                redisTemplate.delete(pageKeys);
                log.debug("清除订单分页缓存，serviceBillId: {}, 清除数量: {}", serviceBillId, pageKeys.size());
            }
            
            // 清除可能包含此订单的通用查询缓存
            String nullIdListPattern = LIST_CACHE_PREFIX + "id_null_*";
            Set<String> nullIdListKeys = redisTemplate.keys(nullIdListPattern);
            if (nullIdListKeys != null && !nullIdListKeys.isEmpty()) {
                redisTemplate.delete(nullIdListKeys);
                log.debug("清除通用列表缓存，serviceBillId: {}, 清除数量: {}", serviceBillId, nullIdListKeys.size());
            }
            
            String nullIdPagePattern = PAGE_CACHE_PREFIX + "id_null_*";
            Set<String> nullIdPageKeys = redisTemplate.keys(nullIdPagePattern);
            if (nullIdPageKeys != null && !nullIdPageKeys.isEmpty()) {
                redisTemplate.delete(nullIdPageKeys);
                log.debug("清除通用分页缓存，serviceBillId: {}, 清除数量: {}", serviceBillId, nullIdPageKeys.size());
            }
            
            // 清除全量缓存
            redisTemplate.delete(ALL_CACHE_KEY);
            
            int totalCleared = (listKeys != null ? listKeys.size() : 0) + 
                             (pageKeys != null ? pageKeys.size() : 0) + 
                             (nullIdListKeys != null ? nullIdListKeys.size() : 0) + 
                             (nullIdPageKeys != null ? nullIdPageKeys.size() : 0) + 1;
            log.info("清除订单缓存成功，serviceBillId: {}, 清除缓存数量: {}", serviceBillId, totalCleared);
            
        } catch (Exception e) {
            log.error("清除订单缓存失败，serviceBillId: {}", serviceBillId, e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    /**
     * 清除患者订单缓存
     */
    private void evictPatientOrderCaches(String patientName) {
        try {
            if (patientName != null && !patientName.trim().isEmpty()) {
                String trimmedName = patientName.trim();
                
                // 清除列表缓存：order_info:list:*_name_patientName
                String listPattern = LIST_CACHE_PREFIX + "*_name_" + trimmedName;
                Set<String> listKeys = redisTemplate.keys(listPattern);
                if (listKeys != null && !listKeys.isEmpty()) {
                    redisTemplate.delete(listKeys);
                    log.debug("清除患者列表缓存，patientName: {}, 清除数量: {}", trimmedName, listKeys.size());
                }
                
                // 清除分页缓存：order_info:page:*_name_patientName_*
                String pagePattern = PAGE_CACHE_PREFIX + "*_name_" + trimmedName + "_*";
                Set<String> pageKeys = redisTemplate.keys(pagePattern);
                if (pageKeys != null && !pageKeys.isEmpty()) {
                    redisTemplate.delete(pageKeys);
                    log.debug("清除患者分页缓存，patientName: {}, 清除数量: {}", trimmedName, pageKeys.size());
                }
                
                // 由于患者姓名更新可能影响无患者名条件的查询，也清除相关缓存
                String nullNameListPattern = LIST_CACHE_PREFIX + "*_name_null";
                Set<String> nullNameListKeys = redisTemplate.keys(nullNameListPattern);
                if (nullNameListKeys != null && !nullNameListKeys.isEmpty()) {
                    redisTemplate.delete(nullNameListKeys);
                    log.debug("清除无患者名列表缓存，patientName: {}, 清除数量: {}", trimmedName, nullNameListKeys.size());
                }
                
                String nullNamePagePattern = PAGE_CACHE_PREFIX + "*_name_null_*";
                Set<String> nullNamePageKeys = redisTemplate.keys(nullNamePagePattern);
                if (nullNamePageKeys != null && !nullNamePageKeys.isEmpty()) {
                    redisTemplate.delete(nullNamePageKeys);
                    log.debug("清除无患者名分页缓存，patientName: {}, 清除数量: {}", trimmedName, nullNamePageKeys.size());
                }
                
                // 清除全量缓存
                redisTemplate.delete(ALL_CACHE_KEY);
                
                int totalCleared = (listKeys != null ? listKeys.size() : 0) + 
                                 (pageKeys != null ? pageKeys.size() : 0) + 
                                 (nullNameListKeys != null ? nullNameListKeys.size() : 0) + 
                                 (nullNamePageKeys != null ? nullNamePageKeys.size() : 0) + 1;
                log.info("清除患者缓存成功，patientName: {}, 清除缓存数量: {}", trimmedName, totalCleared);
            }
        } catch (Exception e) {
            log.error("清除患者缓存失败，patientName: {}", patientName, e);
        }
    }

    @Override
    public void evictSampleCaches(Long serviceBillId) {
        try {
            if (serviceBillId != null) {
                // 清除与该服务单相关的所有样本缓存
                String pattern = SAMPLE_CACHE_PREFIX + "*";
                Set<String> keys = redisTemplate.keys(pattern);
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                    log.info("清除样本缓存成功，serviceBillId: {}, 清除缓存数量: {}", serviceBillId, keys.size());
                }
                
                // 清除服务单样本列表缓存
                String serviceBillCacheKey = generateServiceBillSamplesCacheKey(serviceBillId);
                redisTemplate.delete(serviceBillCacheKey);
                log.debug("清除服务单样本列表缓存，serviceBillId: {}", serviceBillId);
            }
        } catch (Exception e) {
            log.error("清除样本缓存失败，serviceBillId: {}", serviceBillId, e);
        }
    }
    
    @Override
    public void evictSampleCache(String samplerCode) {
        try {
            if (samplerCode != null) {
                String cacheKey = generateSampleInfoCacheKey(samplerCode);
                redisTemplate.delete(cacheKey);
                log.debug("清除样本缓存成功，samplerCode: {}", samplerCode);
            }
        } catch (Exception e) {
            log.error("清除样本缓存失败，samplerCode: {}", samplerCode, e);
        }
    }
    
    @Override
    public void evictAllRelatedCaches() {
        String lockKey = "evict_all_related_caches";
        ReentrantLock lock = getCacheLock(lockKey);
        
        lock.lock();
        try {
            log.info("开始清除所有相关缓存");
            
            // 清除所有订单缓存
            evictAllOrderCaches();
            
            // 清除所有样本缓存
            clearAllSampleCaches();
            
            // 清除其他可能的缓存
            clearOtherRelatedCaches();
            
            log.info("清除所有相关缓存完成");
            
        } catch (Exception e) {
            log.error("清除所有相关缓存失败", e);
        } finally {
            lock.unlock();
            cacheLocks.remove(lockKey);
        }
    }
    
    /**
     * 清除所有样本缓存
     */
    private void clearAllSampleCaches() {
        try {
            String samplePattern = "sample_info:*";
            Set<String> sampleKeys = redisTemplate.keys(samplePattern);
            if (sampleKeys != null && !sampleKeys.isEmpty()) {
                redisTemplate.delete(sampleKeys);
                log.info("清除所有样本缓存成功，清除数量: {}", sampleKeys.size());
            }
            
            String serviceBillSamplePattern = "service_bill_samples:*";
            Set<String> serviceBillSampleKeys = redisTemplate.keys(serviceBillSamplePattern);
            if (serviceBillSampleKeys != null && !serviceBillSampleKeys.isEmpty()) {
                redisTemplate.delete(serviceBillSampleKeys);
                log.info("清除所有服务单样本缓存成功，清除数量: {}", serviceBillSampleKeys.size());
            }
            
        } catch (Exception e) {
            log.error("清除所有样本缓存失败", e);
        }
    }
    
    /**
     * 清除其他相关缓存
     */
    private void clearOtherRelatedCaches() {
        try {
            // 清除通知相关缓存
            String notificationPattern = "notification:*";
            Set<String> notificationKeys = redisTemplate.keys(notificationPattern);
            if (notificationKeys != null && !notificationKeys.isEmpty()) {
                redisTemplate.delete(notificationKeys);
                log.info("清除所有通知缓存成功，清除数量: {}", notificationKeys.size());
            }
            
            // 可以根据需要添加其他类型的缓存清理
            
        } catch (Exception e) {
            log.error("清除其他相关缓存失败", e);
        }
    }
    
    /**
     * 清除所有订单缓存
     */
    private void evictAllOrderCaches() {
        try {
            String pattern = ORDER_CACHE_PREFIX + "*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("清除所有订单缓存成功，清除缓存数量: {}", keys.size());
            } else {
                log.info("没有找到需要清除的订单缓存");
            }
        } catch (Exception e) {
            log.error("清除所有订单缓存失败", e);
        }
    }

    @Override
    public void evictAllPageCaches() {
        try {
            String pagePattern = PAGE_CACHE_PREFIX + "*";
            Set<String> pageKeys = redisTemplate.keys(pagePattern);
            if (pageKeys != null && !pageKeys.isEmpty()) {
                redisTemplate.delete(pageKeys);
                log.info("强制清除所有分页缓存成功，清除缓存数量: {}", pageKeys.size());
            } else {
                log.info("没有找到需要清除的分页缓存");
            }
            
            // 同时清除全量缓存
            redisTemplate.delete(ALL_CACHE_KEY);
            
        } catch (Exception e) {
            log.error("强制清除所有分页缓存失败", e);
        }
    }
    
    // ==================== 缓存键生成方法 ====================
    
    @Override
    public String generateOrderInfoListCacheKey(Long serviceBillId, String patientName) {
        StringBuilder keyBuilder = new StringBuilder(LIST_CACHE_PREFIX);
        
        if (serviceBillId != null) {
            keyBuilder.append("id_").append(serviceBillId);
        } else {
            keyBuilder.append("id_null");
        }
        
        if (patientName != null && !patientName.trim().isEmpty()) {
            keyBuilder.append("_name_").append(patientName.trim());
        } else {
            keyBuilder.append("_name_null");
        }
        
        // 如果两个条件都为null，使用全量缓存键
        if (serviceBillId == null && (patientName == null || patientName.trim().isEmpty())) {
            return ALL_CACHE_KEY;
        }
        
        return keyBuilder.toString();
    }
    
    @Override
    public String generatePageCacheKey(Long serviceBillId, String patientName, int page, int size) {
        StringBuilder keyBuilder = new StringBuilder(PAGE_CACHE_PREFIX);
        
        if (serviceBillId != null) {
            keyBuilder.append("id_").append(serviceBillId);
        } else {
            keyBuilder.append("id_null");
        }
        
        if (patientName != null && !patientName.trim().isEmpty()) {
            keyBuilder.append("_name_").append(patientName.trim());
        } else {
            keyBuilder.append("_name_null");
        }
        
        keyBuilder.append("_page_").append(page).append("_size_").append(size);
        
        return keyBuilder.toString();
    }
    
    @Override
    public String generateSampleInfoCacheKey(String samplerCode) {
        return SAMPLE_CACHE_PREFIX + samplerCode;
    }
    
    @Override
    public String generateServiceBillSamplesCacheKey(Long serviceBillId) {
        return SERVICE_BILL_SAMPLES_PREFIX + serviceBillId;
    }
}
