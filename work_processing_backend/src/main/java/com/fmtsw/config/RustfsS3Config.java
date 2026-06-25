package com.fmtsw.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;

/**
 * RustFS S3客户端配置
 */
@Configuration
@ConfigurationProperties(prefix = "business.rustfs.s3")
@Data
public class RustfsS3Config {

    /**
     * RustFS服务端点
     */
//    private String endpoint;
    private String endpoint = "http://127.0.0.1:9000";
    /**
     * 区域（RustFS不验证区域，可以固定值）
     */
    private String region = "us-east-1";

    /**
     * 访问密钥
     */
//    private String accessKey;
    private String accessKey = "1";

    /**
     * 秘密密钥
     */
//    private String secretKey;
    private String secretKey = "1";

    /**
     * 默认存储桶名称
     */
//    private String bucketName;
    private String bucketName = "1";

    /**
     * 是否强制使用路径样式（RustFS需要启用）
     */
    private boolean forcePathStyle = true;

    /**
     * 创建S3客户端Bean
     *
     * @return S3Client实例
     */
    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)
                        )
                )
                .forcePathStyle(forcePathStyle)
                .build();
    }
}
