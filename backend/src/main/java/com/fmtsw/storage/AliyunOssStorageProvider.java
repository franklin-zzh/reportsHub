package com.fmtsw.storage;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.OSSObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URL;
import java.util.Date;

/**
 * 阿里云 OSS 对象存储提供者（当前主用）
 */
@Service("aliyunOssStorageProvider")
@Primary
@RequiredArgsConstructor
@Slf4j
public class AliyunOssStorageProvider implements ObjectStorageService {

    private final OSS ossClient;

    @Override
    public void putObject(String bucket, String objectKey, InputStream inputStream, long contentLength, String contentType) {
        try {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(contentLength);
            if (contentType != null && !contentType.trim().isEmpty()) {
                metadata.setContentType(contentType);
            }
            ossClient.putObject(bucket, objectKey, inputStream, metadata);
            log.debug("OSS 上传成功: bucket={}, key={}", bucket, objectKey);
        } catch (Exception e) {
            log.error("OSS 上传失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("OSS 上传失败: " + e.getMessage(), e);
        }
    }

    @Override
    public String generatePresignedUrl(String bucket, String objectKey, int expireSeconds) {
        try {
            Date expiration = new Date(System.currentTimeMillis() + (long) expireSeconds * 1000);
            URL url = ossClient.generatePresignedUrl(bucket, objectKey, expiration);
            return url.toString();
        } catch (Exception e) {
            log.error("生成 OSS 预签名 URL 失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("生成预签名 URL 失败: " + e.getMessage(), e);
        }
    }

    @Override
    public InputStream getObjectStream(String bucket, String objectKey) {
        try {
            OSSObject ossObject = ossClient.getObject(bucket, objectKey);
            return ossObject.getObjectContent();
        } catch (Exception e) {
            log.error("获取 OSS 对象流失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("获取对象流失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteObject(String bucket, String objectKey) {
        try {
            ossClient.deleteObject(bucket, objectKey);
            log.info("OSS 删除成功: bucket={}, key={}", bucket, objectKey);
        } catch (Exception e) {
            log.error("OSS 删除失败: bucket={}, key={}", bucket, objectKey, e);
            throw new RuntimeException("OSS 删除失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean doesObjectExist(String bucket, String objectKey) {
        try {
            return ossClient.doesObjectExist(bucket, objectKey);
        } catch (Exception e) {
            log.warn("检查 OSS 对象存在异常: bucket={}, key={}", bucket, objectKey, e);
            return false;
        }
    }

    @Override
    public StorageProviderType getProviderType() {
        return StorageProviderType.ALIYUN_OSS;
    }
}
