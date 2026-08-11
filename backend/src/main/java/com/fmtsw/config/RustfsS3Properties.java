package com.fmtsw.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * RustFS/S3 兼容存储配置（MedReportSync 专用）
 * <p>
 * 用于第三方报告文件上传与查询，桶内根目录统一为 third-party-reports。
 * </p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "business.rustfs.s3")
public class RustfsS3Properties {

    /**
     * S3 端点，例如 https://rustfs.fmtcloud.cn
     */
    private String endpoint;

    /**
     * S3 Region，RustFS 通常使用 us-east-1
     */
    private String region = "us-east-1";

    /**
     * Access Key
     */
    private String accessKey;

    /**
     * Secret Key
     */
    private String secretKey;

    /**
     * 桶名
     */
    private String bucketName;

    /**
     * 是否强制使用路径样式访问（RustFS 必须 true）
     */
    private boolean forcePathStyle = true;

    /**
     * 报告文件在桶内的根目录
     */
    private String rootDirectory = "third-party-reports";
}
