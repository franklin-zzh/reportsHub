package com.fmtsw.service.impl;

import com.fmtsw.dto.YoaiOrderDetailResponse;
import com.fmtsw.service.YoaiApiService;
import com.fmtsw.util.SignUtils;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
public class YoaiApiServiceImpl implements YoaiApiService {

    WebClient webClient;

    @Value("${business.yoai.base-url}")
    private String baseUrl;

    @Value("${business.yoai.business}")
    private String business;

    @Value("${business.yoai.app-id}")
    private String appId;

    @Value("${business.yoai.app-secret}")
    private String appSecret;

    @Value("${business.yoai.app-type}")
    private String appType;

    @Value("${business.yoai.area-num}")
    private String areaNum;

    @Value("${business.yoai.ext-yoai-ut}")
    private String extYoaiUt;

    @Value("${business.yoai.key}")
    private String key;

    @Value("${business.yoai.version}")
    private String version;

    @Value("${business.yoai.channel}")
    private String channel;

    @Value("${business.yoai.client}")
    private String client;

    public YoaiApiServiceImpl() {
        this.webClient = WebClient.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
    }

    /**
     * 获取订单详情
     *
     * @param orderId 订单ID
     * @param messageTime 消息创建时间
     * @return 订单详情
     */
    @Override
    public YoaiOrderDetailResponse getOrderDetail(Long orderId, java.time.LocalDateTime messageTime) {
        log.info("调用先声接口获取订单详情: orderId={}", orderId);

        try {
            // 构建请求头，使用消息创建时间
            Map<String, String> headers = buildHeaders(orderId, messageTime);

            // 发起请求
            YoaiOrderDetailResponse response = webClient
                    .get()
                    .uri(baseUrl + "/std/order/detail?orderId=" + orderId)
                    .headers(httpHeaders -> {
                        headers.forEach(httpHeaders::set);
                    })
                    .retrieve()
                    .bodyToMono(YoaiOrderDetailResponse.class)
                    .timeout(Duration.ofSeconds(30))
                    .block();


            if (response != null && response.getErrorCode() == 200) {
                log.info("获取订单详情成功: orderId={}", orderId);
                return response;
            } else {
                String errorMsg = response != null ? response.getErrorMsg() : "响应为空";
                int errorCode = response != null ? response.getErrorCode() : -1;

                log.error("获取订单详情失败: orderId={}, errorCode={}, errorMsg={}",
                        orderId, errorCode, errorMsg);

                // 根据错误码判断错误类型
                if (errorCode == 404 || errorMsg.contains("订单不存在")) {
                    throw new IllegalArgumentException("订单不存在: " + orderId);
                } else if (errorCode == 400 || errorMsg.contains("参数错误")) {
                    throw new IllegalArgumentException("参数错误: " + errorMsg);
                } else if (errorCode == 401 || errorCode == 403 || errorMsg.contains("权限") || errorMsg.contains("认证")) {
                    throw new SecurityException("权限不足或认证失败: " + errorMsg);
                } else {
                    throw new RuntimeException("获取订单详情失败: " + errorMsg);
                }
            }

        } catch (Exception e) {
            log.error("调用先声接口异常: orderId={}", orderId, e);
            throw new RuntimeException("调用先声接口异常", e);
        }
    }

    /**
     * 构建请求头
     *
     * @param orderId 订单ID
     * @param messageTime 消息创建时间（用于生成一致的时间戳）
     * @return 请求头Map
     */
    private Map<String, String> buildHeaders(Long orderId, java.time.LocalDateTime messageTime) {
        // 使用消息创建时间生成毫秒级时间戳，确保时间戳一致性
        long timestamp = messageTime.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        String timestampStr = String.valueOf(timestamp);
        Map<String, Object> map = new HashMap<>();
        map.put("orderId",orderId);
        String sign = SignUtils.generateSign(map, Long.parseLong(timestampStr),appSecret);

        Map<String, String> headers = new HashMap<>();
        headers.put("Business", business);
        headers.put("appId", appId);
        headers.put("appSecret", appSecret);
        headers.put("Timestamp", timestampStr);
        headers.put("sign", sign);
        headers.put("apptype", appType);
        headers.put("areanum", areaNum);
        headers.put("ext-yoai-ut", extYoaiUt);
        headers.put("key", key);
        headers.put("version", version);
        headers.put("channel", channel);
        headers.put("client", client);

        log.debug("YOAI 请求头时间戳: {}", timestampStr);
        return headers;
    }
}
