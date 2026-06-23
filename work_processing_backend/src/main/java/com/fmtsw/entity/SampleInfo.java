package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 样本信息表，存储样本的详细信息
 */
@Data
public class SampleInfo {
    
    /**
     * 样本信息自增ID
     */
    private Long sampleId;
    
    /**
     * 关联的检测项目ID
     */
    private Long itemId;
    
    /**
     * 样本编码，唯一标识一个样本
     */
    private String samplerCode;
    
    /**
     * 样本用途：true-实验 false/null-备用
     */
    private Boolean samplePurpose;
    
    /**
     * 样本是否终止：0-否 1-是
     */
    private Integer stopBindSampleCode;
    
    /**
     * 实验结果提交次数
     */
    private Integer submissionCount;
    
    /**
     * 样本取样方式：0-默认 1-手术组织 2-穿刺组织
     */
    private Integer samplingType;
    
    /**
     * 样本取样来源（组织来源）
     */
    private String histologicOrigin;
    
    /**
     * 样本取样时间
     */
    private LocalDateTime timeSampling;
    
    /**
     * 样本接收时间
     */
    private LocalDateTime sampleReceiveTime;

    /**
     * 样本确认状态：0-未确认 1-已确认
     */
    private Integer confirmed;

    /**
     * 样本类型名称
     */
    private String sampleTypeName;
    
    /**
     * 样本所属身份编码
     */
    private String identityCode;
    
    /**
     * 样本所属身份描述
     */
    private String identityDesc;
    
    /**
     * 样本所属姓名
     */
    private String identityName;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 报告上传时间（出报告日期）
     */
    private LocalDateTime reportTime;
}
