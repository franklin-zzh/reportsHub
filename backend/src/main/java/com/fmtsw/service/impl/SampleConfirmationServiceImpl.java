package com.fmtsw.service.impl;

import com.fmtsw.dto.SampleConfirmationRequest;
import com.fmtsw.dto.SampleConfirmationResponse;
import com.fmtsw.mapper.SampleInfoMapper;
import com.fmtsw.service.SampleConfirmationService;
import com.fmtsw.service.UnifiedCacheService;
import com.fmtsw.util.SignUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Service
public class SampleConfirmationServiceImpl implements SampleConfirmationService{
    private static final Logger logger = LoggerFactory.getLogger(SampleConfirmationService.class);

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private SampleInfoMapper sampleInfoMapper;

    @Autowired
    private UnifiedCacheService unifiedCacheService;


    /**
     * LIMS API 基础URL
     */
    @Value("${business.lims.api.base-url:http://indigolabs.simceredx.com/}")
    private String limsApiBaseUrl;

    /**
     * LIMS API 私钥
     */
    @Value("${business.lims.api.private-key:8f58e0829eab9f01ec1f85e1ebbfc0f4}")
    private String privateKey;

    /**
     * 来源标识
     */
    private static final String SOURCE = "25";

    /**
     * 确认样品收到
     */
    @Override
    public SampleConfirmationResponse confirmSampleReceived(SampleConfirmationRequest request) {
        try {
            logger.info("开始调用LIMS样品确认收到接口，请求参数：{}", request);

            // 构建API URL
            String apiUrl = limsApiBaseUrl + "/lims/api/open/receiveOrderSample";

            // 生成时间戳和签名
            long timestamp = System.currentTimeMillis();
            // 按照LIMS要求生成签名: md5(私钥 + ts)
            String signInput = privateKey + timestamp;
            String sign = SignUtils.md5(signInput);
            logger.info("签名生成详情 - 私钥: {}, 时间戳: {}, 签名输入: {}, MD5签名: {}",
                    privateKey, timestamp, signInput, sign);

            // 构建请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("source", SOURCE);
            headers.set("ts", String.valueOf(timestamp));
            headers.set("sign", sign);

            logger.info("请求头详情 - source: {}, ts: {}, sign: {}", SOURCE, timestamp, sign);

            // 构建请求实体
            HttpEntity<SampleConfirmationRequest> requestEntity = new HttpEntity<>(request, headers);

            // 发送请求
            logger.info("调用LIMS API：{}", apiUrl);
            ResponseEntity<SampleConfirmationResponse> response = restTemplate.exchange(
                    apiUrl,
                    HttpMethod.POST,
                    requestEntity,
                    SampleConfirmationResponse.class
            );

            if (response.getStatusCode() == HttpStatus.OK) {
                SampleConfirmationResponse responseBody = response.getBody();
                logger.info("LIMS API调用成功，响应：{}", responseBody);

                if (responseBody != null && "0".equals(responseBody.getCode())) {
                    // 根据业务逻辑：接收样本时，会把当前订单下的所有样本都一起接收
                    // 需要根据服务单ID获取该订单下的所有样本，并全部更新为已确认状态
                    try {
                        // 获取该订单下的所有样本
                        Long serviceBillId = Long.parseLong(request.getServiceBillId());
                        List<com.fmtsw.entity.SampleInfo> allSamples = sampleInfoMapper.selectSamplesByServiceBillId(serviceBillId);
                        
                        // 更新该订单下所有样本的确认状态和接收时间
                        for (com.fmtsw.entity.SampleInfo sample : allSamples) {
                            sampleInfoMapper.confirmSampleReceived(sample.getSamplerCode(), 1);
                            logger.info("样本 {} 确认状态已更新为已确认，接收时间已更新", sample.getSamplerCode());
                            
                            // 同步更新Redis缓存中的样本确认状态
                            try {
                                unifiedCacheService.updateSampleConfirmedStatus(sample.getSamplerCode(), 1);
                                logger.debug("样本 {} 的Redis缓存状态已同步更新", sample.getSamplerCode());
                            } catch (Exception cacheException) {
                                logger.warn("更新样本 {} 的Redis缓存状态失败，但不影响主流程", sample.getSamplerCode(), cacheException);
                            }
                        }
                        
                        logger.info("订单 {} 下的所有 {} 个样本都已确认接收", serviceBillId, allSamples.size());
                        
                        // 🔥 使用统一缓存服务清除相关缓存，确保数据一致性
                        try {
                            unifiedCacheService.evictOrderRelatedCaches(serviceBillId);
                            logger.info("已清除订单 {} 相关的所有缓存（订单+样本），确保数据同步", serviceBillId);
                        } catch (Exception cacheException) {
                            logger.warn("清除订单 {} 相关缓存失败，但不影响主流程", serviceBillId, cacheException);
                        }
                    } catch (Exception e) {
                        logger.error("更新样本确认状态和接收时间失败", e);
                        // 数据库更新失败不影响LIMS API的成功响应
                    }
                    return SampleConfirmationResponse.success("样品确认收到成功");
                } else {
                    String errorMsg = responseBody != null ? responseBody.getCode() : "未知错误";
                    logger.error("LIMS API返回错误：{}", errorMsg);
                    return SampleConfirmationResponse.error("样品确认失败：" + errorMsg);
                }
            } else {
                logger.error("LIMS API调用失败，HTTP状态码：{}", response.getStatusCode());
                return SampleConfirmationResponse.error("API调用失败");
            }

        } catch (Exception e) {
            logger.error("调用LIMS样品确认收到接口异常", e);
            return SampleConfirmationResponse.error("系统异常：" + e.getMessage());
        }
    }
}
