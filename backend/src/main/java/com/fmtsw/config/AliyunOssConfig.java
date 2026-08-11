package com.fmtsw.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 OSS 存储配置
 * <p>
 * 从 application.yml 的 business.aliyun-oss 读取配置，
 * 创建 OSS 客户端 Bean，供 AliyunOssFileServiceImpl 使用。
 * </p>
 */
@Configuration
@ConfigurationProperties(prefix = "business.aliyun-oss")
@Data
public class AliyunOssConfig {

    /**
     * OSS 地域节点，如 oss-cn-beijing.aliyuncs.com
     */
    private String endpoint;

    /**
     * AccessKey ID
     */
    private String accessKeyId;

    /**
     * AccessKey Secret
     */
    private String accessKeySecret;

    /**
     * 存储桶名称
     */
    private String bucketName;

    /**
     * 创建 OSS 客户端 Bean
     *
     * @return OSS 客户端实例
     */
    @Bean
    public OSS ossClient() {
        return new OSSClientBuilder()
                .build(endpoint, accessKeyId, accessKeySecret);
    }
}
