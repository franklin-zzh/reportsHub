package com.fmtsw.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * ReportPush 报告推送专用 RustFS/S3 存储配置
 * <p>
 * 独立桶（默认 fmt-report-push），凭证按该容器单独分配（每桶一套 key/secret）。
 * 桶内目录分类：{hospitalId}/{yyyy}/{MM}/{sampleCode}_{文件名}
 * </p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "business.report-push.s3")
public class ReportPushS3Properties {

    /**
     * S3 端点，例如 https://rustfs.fmtcloud.cn
     */
    private String endpoint;

    /**
     * S3 Region，RustFS 通常使用 us-east-1
     */
    private String region = "us-east-1";

    /**
     * Access Key（该桶容器专属）
     */
    private String accessKey;

    /**
     * Secret Key（该桶容器专属）
     */
    private String secretKey;

    /**
     * 桶名（默认 fmt-report-push）
     */
    private String bucketName = "fmt-report-push";

    /**
     * 是否强制路径样式访问（RustFS 必须 true）
     */
    private boolean forcePathStyle = true;
}
