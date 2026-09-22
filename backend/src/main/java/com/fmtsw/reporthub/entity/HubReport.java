package com.fmtsw.reporthub.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告业务实体与版本主表实体 (db_report_bridge.hub_report)
 */
@Data
public class HubReport {

    private Long id;

    /** 报告业务全局唯一标识 (如 REP_20260915_001) */
    private String reportId;

    /** 实验室送检编号 (内部单号 sample_id) */
    private String sampleCode;

    /** 样本管编码 (医院条码 tube_id) */
    private String tubeId;

    /** 患者姓名 */
    private String patientName;

    /** 所属机构名 (agent) */
    private String agentName;

    /** 检测项目 (16S/18S/宏基因等) */
    private String testItem;

    /** 报告版本号 (1, 2, 3...) */
    private Integer version;

    /** 状态: DRAFT, AUDITED, ISSUED, REVISED, CANCELLED */
    private String reportStatus;

    /** 是否当前最新有效版本: 1是 0否 */
    private Integer isLatest;

    /** 若已修订，指向替代的新版本 report_id */
    private String supersededBy;

    /** 作废/撤回原因 */
    private String cancelReason;

    /** 本地服务器物理完整路径 (Agent 发现后持久化) */
    private String reportPath;

    /** 正式签发时间 */
    private LocalDateTime issuedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
