package com.fmtsw.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.InputStream;
import java.time.Duration;

/**
 * S3 兼容存储提供者（支持 RustFS / MinIO / AWS S3）
 */
@Service("s3CompatibleStorageProvider")
@Slf4j
public class S3CompatibleStorageProvider implements ObjectStorageService {

    @Autowired(required = false)
    private S3Client s3Client;

    @Autowired(required = false)
    private S3Presigner s3Presigner;

    @Override
    public void putObject(String bucket, String objectKey, InputStream inputStream, long contentLength, String contentType) {
        checkInitialized();
        try {
            PutObjectRequest.Builder builder = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .contentLength(contentLength);
            if (contentType != null && !contentType.trim().isEmpty()) {
                builder.contentType(contentType);
            }
            s3Client.putObject(builder.build(), RequestBody.fromInputStream(inputStream, contentLength));
            log.debug("S3 上传成功: bucket={}, key={}", bucket, objectKey);
        } catch (Exception e) {
            log.error("S3 上传失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("S3 上传失败: " + e.getMessage(), e);
        }
    }

    @Override
    public String generatePresignedUrl(String bucket, String objectKey, int expireSeconds) {
        checkPresigner();
        try {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(expireSeconds))
                    .getObjectRequest(getObjectRequest)
                    .build();
            PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(presignRequest);
            return presigned.url().toString();
        } catch (Exception e) {
            log.error("生成 S3 预签名 URL 失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("生成 S3 预签名 URL 失败: " + e.getMessage(), e);
        }
    }

    @Override
    public InputStream getObjectStream(String bucket, String objectKey) {
        checkInitialized();
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            return s3Client.getObject(request);
        } catch (Exception e) {
            log.error("获取 S3 对象流失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("获取 S3 对象流失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteObject(String bucket, String objectKey) {
        checkInitialized();
        try {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            s3Client.deleteObject(request);
            log.info("S3 删除成功: bucket={}, key={}", bucket, objectKey);
        } catch (Exception e) {
            log.error("S3 删除失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("S3 删除失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean doesObjectExist(String bucket, String objectKey) {
        checkInitialized();
        try {
            HeadObjectRequest request = HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            s3Client.headObject(request);
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (Exception e) {
            log.warn("检查 S3 对象存在异常: bucket={}, key={}", bucket, objectKey, e);
            return false;
        }
    }

    @Override
    public StorageProviderType getProviderType() {
        return StorageProviderType.RUSTFS_S3;
    }

    private void checkInitialized() {
        if (s3Client == null) {
            throw new IllegalStateException("S3Client 未配置或初始化失败");
        }
    }

    private void checkPresigner() {
        if (s3Presigner == null) {
            throw new IllegalStateException("S3Presigner 未配置或初始化失败");
        }
    }
}
