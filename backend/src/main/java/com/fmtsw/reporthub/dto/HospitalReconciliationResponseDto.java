package com.fmtsw.reporthub.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 医院开放接口 - 每日对账响应报文 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HospitalReconciliationResponseDto {

    /** 医院编号 */
    private String hospitalId;

    /** 对账日期 (yyyy-MM-dd) */
    private String date;

    /** 应收报告总数 */
    private Long totalCount;

    /** 医院已回执确认数 (ACKED) */
    private Long ackedCount;

    /** 已发送待确认数 (NOTIFIED) */
    private Long notifiedCount;

    /** 异常/未成功数 (DEAD/PENDING/RETRY) */
    private Long abnormalCount;

    /** 报告明细列表 */
    private List<ReconciliationItem> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationItem {
        /** 医院 LIS 条码号 (样本管编码) */
        private String barCode;

        /** 富玛特实验室送检编号 */
        private String fmtSampleCode;

        /** 患者姓名 */
        private String patientName;

        /** 检测项目 */
        private String testItem;

        /** 报告版本 */
        private Integer version;

        /** 投递状态 (ACKED, NOTIFIED, PENDING, DEAD 等) */
        private String deliveryStatus;

        /** 医院回执时间 */
        private String ackedAt;

        /** 异常原因 (若有) */
        private String failReason;

        /** 永久只读查看链接 (点击 302 重定向至有效 PDF) */
        private String viewUrl;
    }
}
