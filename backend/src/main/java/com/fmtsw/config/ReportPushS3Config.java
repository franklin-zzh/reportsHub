package com.fmtsw.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

/**
 * ReportPush 报告推送专用 S3 客户端（独立桶 + 独立凭证）
 * <p>
 * 与 MedReportSync 的 {@link RustfsS3Config#s3Client} 相互独立：
 * fmt-report-push 桶按容器单独分配 key/secret，不能复用其他桶的凭证。
 * </p>
 */
@Configuration
public class ReportPushS3Config {

    @Bean("reportPushS3Client")
    public S3Client reportPushS3Client(ReportPushS3Properties properties) {
        return S3Client.builder()
                .endpointOverride(URI.create(properties.getEndpoint()))
                .region(Region.of(properties.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.getAccessKey(), properties.getSecretKey())))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(properties.isForcePathStyle())
                        .build())
                .build();
    }
}
