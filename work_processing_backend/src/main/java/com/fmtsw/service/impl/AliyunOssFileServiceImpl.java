package com.fmtsw.service.impl;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import com.fmtsw.config.AliyunOssConfig;
import com.fmtsw.service.AliyunOssFileService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 阿里云 OSS 文件存储服务实现
 * <p>
 * 完全替代原 RustfsFileServiceImpl，通过阿里云 OSS SDK 进行文件上传、删除等操作。
 * </p>
 */
@Service
@Slf4j
public class AliyunOssFileServiceImpl implements AliyunOssFileService {

    @Autowired
    private OSS ossClient;

    @Autowired
    private AliyunOssConfig aliyunOssConfig;

    /**
     * 初始化存储桶
     */
    @PostConstruct
    @Override
    public void initializeBucket() {
        try {
            createBucketIfNotExists(aliyunOssConfig.getBucketName());
        } catch (Exception e) {
            log.error("初始化阿里云OSS存储桶失败", e);
        }
    }

    /**
     * 创建存储桶（如果不存在）
     *
     * @param bucketName 存储桶名称
     */
    @Override
    public void createBucketIfNotExists(String bucketName) {
        try {
            if (ossClient.doesBucketExist(bucketName)) {
                log.info("存储桶已存在，跳过创建: {}", bucketName);
                return;
            }
            ossClient.createBucket(bucketName);
            log.info("存储桶创建成功: {}", bucketName);
        } catch (Exception e) {
            log.error("创建存储桶失败: {}", bucketName, e);
            throw new RuntimeException("创建存储桶失败: " + bucketName, e);
        }
    }

    /**
     * 上传文件（从输入流）
     *
     * @param inputStream   输入流
     * @param objectKey     对象键
     * @param contentLength 内容长度
     * @return 上传成功返回true
     */
    @Override
    public boolean uploadFile(InputStream inputStream, String objectKey, long contentLength) {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(contentLength);
        ossClient.putObject(aliyunOssConfig.getBucketName(), objectKey, inputStream, metadata);
        log.info("文件上传成功: {}", objectKey);
        return true;
    }

    /**
     * 删除文件
     *
     * @param objectKey 对象键
     * @return 删除成功返回true
     */
    @Override
    public boolean deleteFile(String objectKey) {
        try {
            ossClient.deleteObject(aliyunOssConfig.getBucketName(), objectKey);
            log.info("文件删除成功: {}", objectKey);
            return true;
        } catch (Exception e) {
            log.error("文件删除失败: {}", objectKey, e);
            return false;
        }
    }

    /**
     * 生成带时间戳的文件名
     *
     * @param originalFilename 原始文件名
     * @return 带时间戳的文件名
     */
    @Override
    public String generateTimestampFilename(String originalFilename) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            String name = originalFilename.substring(0, dotIndex);
            String extension = originalFilename.substring(dotIndex);
            return name + "_" + timestamp + extension;
        } else {
            return originalFilename + "_" + timestamp;
        }
    }

    /**
     * 生成对象键（包含路径结构）
     *
     * @param category 分类（如：reports, samples, experiments等）
     * @param filename 文件名
     * @return 对象键
     */
    @Override
    public String generateObjectKey(String category, String filename) {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        return String.format("%s/%s/%s", category, date, filename);
    }

    /**
     * 生成文件访问URL
     * <p>
     * 阿里云 OSS URL 格式: https://{bucketName}.{endpoint}/{objectKey}
     * </p>
     *
     * @param objectKey 对象键
     * @return 完整的文件访问URL
     */
    @Override
    public String generateFileUrl(String objectKey) {
        String endpoint = aliyunOssConfig.getEndpoint();
        String bucketName = aliyunOssConfig.getBucketName();

        // OSS 标准 URL: https://{bucket}.{endpoint}/{key}
        return String.format("https://%s.%s/%s", bucketName, endpoint, objectKey);
    }

    /**
     * 从文件URL中提取对象键
     *
     * @param fileUrl 文件URL
     * @return 对象键
     */
    @Override
    public String extractObjectKeyFromUrl(String fileUrl) {
        try {
            String endpoint = aliyunOssConfig.getEndpoint();
            String bucketName = aliyunOssConfig.getBucketName();

            // OSS URL 格式: https://{bucket}.{endpoint}/{key}
            String prefix = String.format("https://%s.%s/", bucketName, endpoint);
            if (fileUrl.startsWith(prefix)) {
                return fileUrl.substring(prefix.length());
            }

            log.warn("无法从URL中提取对象键: {}", fileUrl);
            return null;
        } catch (Exception e) {
            log.error("提取对象键失败: {}", fileUrl, e);
            return null;
        }
    }
}
