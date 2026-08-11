package com.fmtsw.service;

import lombok.Data;

import java.io.InputStream;
import java.util.List;

/**
 * RustFS/S3 报告文件服务
 */
public interface RustfsS3FileService {

    /**
     * 列出指定医院前缀下的报告文件（基于对象 lastModified 过滤时间范围）
     * <p>注意：S3 对象 key 不含 serviceBillId，该参数在对象层无法精确过滤，请优先使用数据库记录查询。</p>
     *
     * @param hospitalId    医院编号
     * @param serviceBillId 订单/条码号（S3 层忽略，仅供接口签名一致）
     * @param startTime     文件上传开始时间，格式 yyyy-MM-dd HH:mm:ss（可选）
     * @param endTime       文件上传结束时间，格式 yyyy-MM-dd HH:mm:ss（可选）
     * @return 报告文件列表
     */
    List<S3ObjectInfo> listReports(String hospitalId, String serviceBillId, String startTime, String endTime);

    /**
     * 生成带签名的下载 URL
     *
     * @param objectKey         S3 对象 key
     * @param expirationMinutes URL 有效期，单位分钟
     * @return 下载 URL
     */
    String generatePresignedUrl(String objectKey, long expirationMinutes);

    /**
     * 下载文件内容为字节数组
     *
     * @param objectKey S3 对象 key
     * @return 文件字节数组
     */
    byte[] downloadAsBytes(String objectKey);

    /**
     * 删除 S3 对象
     *
     * @param objectKey S3 对象 key
     */
    void deleteObject(String objectKey);

    /**
     * 上传报告文件，按 {root}/{hospitalId}/{yyyy}/{MM}/{原始文件名} 存储（文件名不做任何加工）
     *
     * @param hospitalId    医院编号
     * @param serviceBillId 订单/条码号（仅作为上传来源标识，不参与对象 key）
     * @param filename      原始文件名（直接作为对象名，如 report.pdf）
     * @param inputStream   文件输入流
     * @param contentLength 文件大小
     * @return 上传后的 S3 对象 key
     */
    String uploadReport(String hospitalId, String serviceBillId, String filename, InputStream inputStream, long contentLength);

    /**
     * S3 对象信息
     */
    @Data
    class S3ObjectInfo {
        /**
         * S3 对象 key，例如 third-party-reports/H001/2025/07/123456.pdf
         */
        private String key;

        /**
         * 文件名
         */
        private String fileName;

        /**
         * 文件大小（字节）
         */
        private Long size;

        /**
         * 最后修改时间，格式 yyyy-MM-dd HH:mm:ss
         */
        private String lastModified;
    }
}
