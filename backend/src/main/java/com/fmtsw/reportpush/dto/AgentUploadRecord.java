package com.fmtsw.reportpush.dto;

import lombok.Data;

/**
 * Agent 上报的单条报告记录（本地 Agent 已上传 RustFS 的文件 + 匹配结果）
 */
@Data
public class AgentUploadRecord {

    /** 采样编码（samplelist.sample_id） */
    private String sampleCode;

    /** 患者姓名 */
    private String patientName;

    /** 机构名 */
    private String agentName;

    /** 销售名 */
    private String sellerName;

    /** 样本管编码（samplelist.tube_id，可选） */
    private String tubeId;

    /** 报告文件名 */
    private String fileName;

    /** RustFS 对象 key（必填，唯一） */
    private String objectKey;

    /** 公开读 URL */
    private String fileUrl;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 上传时间 yyyy-MM-dd HH:mm:ss（可选） */
    private String uploadedAt;

    /** 匹配方式：sample_code / code_segment / name / both */
    private String matchedBy;

    /** 报告目录批次日期（如 202608） */
    private String reportDate;
}
