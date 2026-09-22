package com.fmtsw.reporthub.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报告文件资产表实体 (db_report_bridge.hub_report_file)
 */
@Data
public class HubReportFile {

    private Long id;

    /** 关联 hub_report.report_id */
    private String reportId;

    /** 类型: RAW(原始母档) / DERIVED_COMPRESSED(派生压缩档) */
    private String fileType;

    /** 提供商: ALIYUN_OSS / RUSTFS_S3 */
    private String storageProvider;

    /** 存储桶名 */
    private String bucketName;

    /** 对象键 */
    private String objectKey;

    /** 文件名 */
    private String fileName;

    /** 本地服务器物理完整路径 */
    private String filePath;

    /** 文件字节大小 */
    private Long fileSize;

    /** SHA-256 校验和 */
    private String sha256Hash;

    /** 是否含电子签章/CA数字证书: 1是(严禁改动) 0否 */
    private Integer isDigitallySigned;

    /** 压缩率百分比 */
    private BigDecimal compressionRatio;

    private LocalDateTime createdAt;
}
