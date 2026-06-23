package com.fmtsw.service;


import java.io.InputStream;


/**
 * RustFS文件存储服务
 * 提供文件上传功能
 */

public interface RustfsFileService {

    void initializeBucket();
    void createBucketIfNotExists(String bucketName);
    boolean uploadFile(InputStream inputStream, String objectKey, long contentLength);
    boolean deleteFile(String objectKey);
    String generateTimestampFilename(String originalFilename);
    String generateObjectKey(String category, String filename);
    String generateFileUrl(String objectKey);
    String extractObjectKeyFromUrl(String fileUrl);
}
