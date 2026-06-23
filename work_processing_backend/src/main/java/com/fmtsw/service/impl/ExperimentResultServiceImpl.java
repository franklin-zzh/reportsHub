package com.fmtsw.service.impl;


import com.fmtsw.dto.ExperimentResultRequest;
import com.fmtsw.service.ExperimentResultService;
import com.fmtsw.util.SignUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
@Slf4j
public class ExperimentResultServiceImpl implements ExperimentResultService {
    @Autowired
    private RestTemplate restTemplate;


    /**
     * LIMS API 基础URL
     */
    @Value("${business.lims.api.base-url:http://indigolabs.simceredx.com}")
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
     * 保存实验结果
     *
     * @param request 实验结果请求
     * @return 保存结果响应
     */
    @Override
    public Object saveExperimentResult(ExperimentResultRequest request) {
        try {
            log.info("开始调用LIMS保存实验结果接口，请求参数：{}", request);

            // 构建API URL
            String apiUrl = limsApiBaseUrl + "/lims/api/open/saveResult";

            // 生成时间戳和签名
            long timestamp = System.currentTimeMillis();
            // 按照LIMS要求生成签名: md5(私钥 + ts)
            String signInput = privateKey + timestamp;
            String sign = SignUtils.md5(signInput);
            log.info("签名生成详情 - 私钥: {}, 时间戳: {}, 签名输入: {}, MD5签名: {}",
                    privateKey, timestamp, signInput, sign);

            // 构建请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("source", SOURCE);
            headers.set("ts", String.valueOf(timestamp));
            headers.set("sign", sign);

            log.info("请求头详情 - source: {}, ts: {}, sign: {}", SOURCE, timestamp, sign);

            // 构建请求实体
            HttpEntity<ExperimentResultRequest> requestEntity = new HttpEntity<>(request, headers);

            // 发送请求，直接返回Object类型以保持LIMS原生响应
            log.info("调用LIMS API：{}", apiUrl);
            ResponseEntity<Object> response = restTemplate.exchange(
                    apiUrl,
                    HttpMethod.POST,
                    requestEntity,
                    Object.class
            );

            if (response.getStatusCode() == HttpStatus.OK) {
                Object result = response.getBody();
                log.info("LIMS API调用成功，HTTP状态码：{}，原生响应体：{}", response.getStatusCode(), result);
                return result;
            } else {
                log.error("LIMS API调用失败，状态码：{}", response.getStatusCode());
                // 对于HTTP错误，也使用统一格式
                return Map.of("code", 500, "msg", "LIMS API调用失败，状态码：" + response.getStatusCode(), "data", null);
            }

        } catch (Exception e) {
            log.error("保存实验结果失败", e);
            // 异常时也使用统一格式
            return Map.of("code", 500, "msg", "系统异常：" + e.getMessage(), "data", null);
        }
    }


}
