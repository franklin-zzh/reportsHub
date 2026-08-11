package com.fmtsw.medreportsync.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告文件记录实体（db_report_bridge.med_report_file）
 */
@Data
public class MedReportFile {

    /**
     * 主键
     */
    private Long id;

    /**
     * 医院编号
     */
    private String hospitalId;

    /**
     * 第三方服务单号/条码号（医院内唯一）
     */
    private String serviceBillId;

    /**
     * RustFS/S3 对象 key
     */
    private String s3ObjectKey;

    /**
     * 原始文件名（直接使用上传文件名，不加工）
     */
    private String fileName;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 报告时间（默认取上传时间，第三方按订单时间范围查询）
     */
    private LocalDateTime reportTime;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
