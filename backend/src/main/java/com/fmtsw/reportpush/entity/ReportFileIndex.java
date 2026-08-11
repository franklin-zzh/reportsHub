package com.fmtsw.reportpush.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告文件索引（db_report_bridge.report_file_index）
 * <p>
 * 由本地报告服务器上的 Agent 守护脚本上报：扫描本地报告目录 → 与本地订单库
 * samplelist 匹配 → 上传 RustFS 固定 key → 上报记录。云端 ReportPush 仅基于
 * 本表 + RustFS 工作，不直接访问本地目录。
 * </p>
 */
@Data
public class ReportFileIndex {

    private Long id;

    /** 采样编码（samplelist.sample_id） */
    private String sampleCode;

    /** 患者姓名（samplelist.name） */
    private String patientName;

    /** 机构名（samplelist.agent） */
    private String agentName;

    /** 销售名（samplelist.seller） */
    private String sellerName;

    /** 样本管编码（samplelist.tube_id，可选） */
    private String tubeId;

    /** 报告文件名 */
    private String fileName;

    /** RustFS 对象 key */
    private String objectKey;

    /** 公开读 URL */
    private String fileUrl;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 上传时间（Agent 侧） */
    private LocalDateTime uploadedAt;

    /** Agent 匹配方式：sample_code / code_segment / name / both */
    private String matchedBy;

    /** 报告目录批次日期（如 202608） */
    private String reportDate;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
