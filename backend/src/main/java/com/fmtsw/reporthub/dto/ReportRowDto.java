package com.fmtsw.reporthub.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分发中台综合展板单行 DTO
 */
@Data
public class ReportRowDto {

    private Long reportDbId;

    /** 投递目标 ID（hub_delivery_target.id）：重推分发与投递流水查询以此为准 */
    private Long targetId;

    /** 报告业务编号 */
    private String reportId;

    /** 实验室送检单号 */
    private String sampleCode;

    /** 样本管编码 (医院条码) */
    private String tubeId;

    /** 患者姓名 */
    private String patientName;

    /** 所属机构名 */
    private String agentName;

    /** 医院编号 */
    private String hospitalId;

    /** 医院名称 */
    private String hospitalName;

    /** 检测项目 */
    private String testItem;

    /** 报告版本 */
    private Integer version;

    /** 是否最新版 */
    private Boolean isLatest;

    /** 报告状态 */
    private String reportStatus;

    /** 投递状态 (PENDING, NOTIFIED, CLAIMED, ACKED, DEAD 等) */
    private String deliveryStatus;

    /** 重试次数 */
    private Integer retryCount;

    /** 文件大小 (字节) */
    private Long fileSize;

    /** 文件名 */
    private String fileName;

    /** 衍生压缩比 */
    private String compressionRatio;

    /** 电子签章标记 */
    private Boolean isDigitallySigned;

    /** 累计查看/下载次数 */
    private Integer fetchedCount;

    /** 首次下载时间 */
    private LocalDateTime firstFetchedAt;

    /** 医院最终ACK时间 */
    private LocalDateTime ackedAt;

    /** 失败原因 */
    private String failReason;

    /** 只读直链 URL */
    private String viewUrl;

    /** 本地服务器物理完整路径 */
    private String reportPath;

    /** 签发/更新时间 */
    private LocalDateTime updatedAt;
}
