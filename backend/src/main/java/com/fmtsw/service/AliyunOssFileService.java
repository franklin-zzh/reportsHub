package com.fmtsw.service;


import java.io.InputStream;


/**
 * 文件存储服务接口
 * <p>
 * 定义文件上传、删除、URL生成等操作，当前由 {@link com.fmtsw.service.impl.AliyunOssFileServiceImpl} 实现。
 * </p>
 */

public interface AliyunOssFileService {

    void initializeBucket();
    void createBucketIfNotExists(String bucketName);
    boolean uploadFile(InputStream inputStream, String objectKey, long contentLength);
    boolean deleteFile(String objectKey);
    String generateTimestampFilename(String originalFilename);
    String generateObjectKey(String category, String filename);
    String generateFileUrl(String objectKey);
    String extractObjectKeyFromUrl(String fileUrl);
}
