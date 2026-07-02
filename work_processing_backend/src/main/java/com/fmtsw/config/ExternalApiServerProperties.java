package com.fmtsw.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * 外部第三方接口服务端鉴权配置
 * <p>
 * 用于给其他医院/第三方系统调用本系统标准接口时做 AppKey + AppSecret 校验。
 * 配置示例：
 * <pre>
 * business:
 *   external-api:
 *     server:
 *       enabled: true
 *       clients:
 *         hospital-a:
 *           app-key: ${HOSPITAL_A_APP_KEY:xxx}
 *           app-secret: ${HOSPITAL_A_APP_SECRET:xxx}
 *           allowed-hospital-ids: "H001"   # 仅允许查询该医院数据，* 表示不限制
 * </pre>
 * </p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "business.external-api.server")
public class ExternalApiServerProperties {

    /**
     * 是否启用外部接口鉴权，默认启用
     */
    private boolean enabled = true;

    /**
     * 注册的第三方客户端，key 为客户端标识
     */
    private Map<String, Client> clients = new HashMap<>();

    /**
     * 单个客户端配置
     */
    @Data
    public static class Client {
        /**
         * 客户端 appKey
         */
        private String appKey;

        /**
         * 客户端 appSecret
         */
        private String appSecret;

        /**
         * 允许查询的医院ID列表，逗号分隔；"*" 表示不限制
         */
        private String allowedHospitalIds = "*";
    }
}
