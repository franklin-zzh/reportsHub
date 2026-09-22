package com.fmtsw.storage;

import java.io.InputStream;

/**
 * 统一对象存储抽象服务接口 (S3/OSS SPI)
 * <p>
 * 屏蔽底层具体存储实现（阿里云 OSS / RustFS / MinIO / AWS S3），
 * 提供上传、预签名安全直链生成、流式读取与删除能力。
 * </p>
 */
public interface ObjectStorageService {

    /**
     * 上传文件对象
     *
     * @param bucket        存储桶名
     * @param objectKey     对象键 (Key)
     * @param inputStream   数据输入流
     * @param contentLength 内容字节长度
     * @param contentType   MIME 类型 (如 application/pdf)
     */
    void putObject(String bucket, String objectKey, InputStream inputStream, long contentLength, String contentType);

    /**
     * 生成带有时效的预签名下载/预览 URL
     *
     * @param bucket        存储桶名
     * @param objectKey     对象键
     * @param expireSeconds 有效期 (秒)
     * @return 预签名只读 URL
     */
    String generatePresignedUrl(String bucket, String objectKey, int expireSeconds);

    /**
     * 获取对象的输入流（用于中台中转代理下载）
     *
     * @param bucket    存储桶名
     * @param objectKey 对象键
     * @return 输入流
     */
    InputStream getObjectStream(String bucket, String objectKey);

    /**
     * 删除对象
     *
     * @param bucket    存储桶名
     * @param objectKey 对象键
     */
    void deleteObject(String bucket, String objectKey);

    /**
     * 检查对象是否存在
     *
     * @param bucket    存储桶名
     * @param objectKey 对象键
     * @return 是否存在
     */
    boolean doesObjectExist(String bucket, String objectKey);

    /**
     * 获取当前提供商类型
     */
    StorageProviderType getProviderType();
}
