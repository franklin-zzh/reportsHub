package com.fmtsw.reporthub.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投递目标流转表实体 (db_report_bridge.hub_delivery_target)
 */
@Data
public class HubDeliveryTarget {

    private Long id;

    /** 关联 hub_report.report_id */
    private String reportId;

    /** 关联 hub_hospital_config.hospital_id */
    private String hospitalId;

    /** 医院LIS条码号 (样本管编码) */
    private String barCode;

    /** 医院院内原始订单号 */
    private String hospitalOrderId;

    /** 投递状态: PENDING, SENDING, NOTIFIED, CLAIMED, ACKED, RETRY_SCHEDULED, DEAD */
    private String deliveryStatus;

    /** 已重试次数 */
    private Integer retryCount;

    /** 下次计划重试时间 */
    private LocalDateTime nextRetryTime;

    /** 最后发送调用时间 */
    private LocalDateTime lastSentTime;

    /** 下载/查看累计次数 */
    private Integer fetchedCount;

    /** 首次被查看/下载时间 */
    private LocalDateTime firstFetchedAt;

    /** 医院 LIS 最终业务回执时间 */
    private LocalDateTime ackedAt;

    /** 最后失败原因 */
    private String failReason;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
