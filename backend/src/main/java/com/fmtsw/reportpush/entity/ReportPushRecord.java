package com.fmtsw.reportpush.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告推送记录（db_report_bridge.report_push_record）
 * <p>
 * 每个采样编码一条记录；push_status：0 未上传 1 已上传 2 推送成功 3 推送失败
 * </p>
 */
@Data
public class ReportPushRecord {

    private Long id;

    /** 采样编码（patient_database.samplelist.sample_id） */
    private String sampleCode;

    /** 姓名快照 */
    private String patientName;

    /** 手机号（可选） */
    private String mobile;

    /** 机构名快照 */
    private String agentName;

    /** 销售名快照 */
    private String sellerName;

    /** RustFS 对象 key */
    private String fileObjectKey;

    /** 公开下载 URL */
    private String fileUrl;

    /** 报告文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 状态：0 未上传 1 已上传 2 推送成功 3 推送失败 */
    private Integer pushStatus;

    /** 推送时间 */
    private LocalDateTime pushTime;

    /** 失败原因 */
    private String failReason;

    /** 上传时间 */
    private LocalDateTime uploadedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
