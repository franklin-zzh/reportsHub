package com.fmtsw.reporthub.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 推送给医院 Webhook 的极简 Payload DTO
 */
@Data
@Builder
public class ReportPushPayloadDto {

    /** 事件通知唯一标识 */
    private String eventId;

    /** 事件类型: REPORT_ISSUED(新签发) / REPORT_REVISED(修订) / REPORT_CANCELLED(撤回) */
    private String eventType;

    /** 医院唯一编号 */
    private String hospitalCode;

    /** 医院 LIS 条码号 (对应样本管编码) */
    private String barCode;

    /** 医院院内单号 (若有) */
    private String orderCode;

    /** 富玛特实验室送检编号 */
    private String fmtSampleCode;

    /** 报告业务唯一标识 */
    private String reportId;

    /** 报告版本号 */
    private Integer reportVersion;

    /** 被替代的旧版本报告标识 (修订时提供) */
    private String supersededReportId;

    /** 患者姓名 (供医院防串单核对) */
    private String patientName;

    /** 检测项目 (16S/18S/宏基因等) */
    private String testItem;

    /** 报告状态 */
    private String reportStatus;

    /** 报告出具时间 */
    private String reportTime;

    /** 受控只读下载直链 (带签名时效) */
    private String pdfUrl;

    /** 永久只读网关直链 (302 动态跳转，医院免维护有效期) */
    private String viewUrl;

    /** 发送时间戳 (毫秒) */
    private Long timestamp;
}
