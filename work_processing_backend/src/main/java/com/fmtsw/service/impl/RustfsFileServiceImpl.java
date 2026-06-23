package com.fmtsw.service.impl;

import com.fmtsw.config.RustfsS3Config;
import com.fmtsw.service.RustfsFileService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Slf4j
public class RustfsFileServiceImpl implements RustfsFileService {
    @Autowired
    private S3Client s3Client;

    @Autowired
    private RustfsS3Config rustfsConfig;

    /**
     * 初始化存储桶
     */
    @PostConstruct
    @Override
    public void initializeBucket() {
        try {
            createBucketIfNotExists(rustfsConfig.getBucketName());
        } catch (Exception e) {
            log.error("初始化RustFS存储桶失败", e);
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
            // 首先检查桶是否已存在，避免不必要的创建操作
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
            log.info("存储桶已存在，跳过创建: {}", bucketName);
            return;
        } catch (Exception e) {
            // 桶不存在或无法访问，继续尝试创建
            log.debug("检查存储桶存在性时出现异常，将尝试创建: {}", bucketName);
        }
        
        try {
            s3Client.createBucket(CreateBucketRequest.builder()
                    .bucket(bucketName)
                    .build());
            log.info("存储桶创建成功: {}", bucketName);
        } catch (BucketAlreadyExistsException | BucketAlreadyOwnedByYouException e) {
            log.info("存储桶已存在: {}", bucketName);
        } catch (Exception e) {
            log.error("创建存储桶失败: {}", bucketName, e);
            throw new RuntimeException("创建存储桶失败", e);
        }
    }


    /**
     * 上传文件（从输入流）
     *
     * @param inputStream 输入流
     * @param objectKey   对象键
     * @param contentLength 内容长度
     * @return 上传成功返回true
     */
    @Override
    public boolean uploadFile(InputStream inputStream, String objectKey, long contentLength) {
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(rustfsConfig.getBucketName())
                            .key(objectKey)
                            .contentLength(contentLength)
                            .build(),
                    RequestBody.fromInputStream(inputStream, contentLength)
            );
            log.info("文件上传成功: {}", objectKey);
            return true;
        } catch (Exception e) {
            log.error("文件上传失败: {}", objectKey, e);
            return false;
        }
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
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(rustfsConfig.getBucketName())
                    .key(objectKey)
                    .build());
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
     *
     * @param objectKey 对象键
     * @return 完整的文件访问URL
     */
    @Override
    public String generateFileUrl(String objectKey) {
        // 构建完整的文件访问URL
        // 格式: http://endpoint/bucketName/objectKey
        String endpoint = rustfsConfig.getEndpoint();
        String bucketName = rustfsConfig.getBucketName();
        
        // 确保endpoint不以/结尾
        if (endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        
        return String.format("%s/%s/%s", endpoint, bucketName, objectKey);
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
            String endpoint = rustfsConfig.getEndpoint();
            String bucketName = rustfsConfig.getBucketName();
            
            // 确保endpoint不以/结尾
            if (endpoint.endsWith("/")) {
                endpoint = endpoint.substring(0, endpoint.length() - 1);
            }
            
            String prefix = String.format("%s/%s/", endpoint, bucketName);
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
