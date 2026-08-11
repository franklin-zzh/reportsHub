package com.fmtsw.medreportsync.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 第三方医院配置实体（db_report_bridge.med_hospital_config）
 */
@Data
public class MedHospitalConfig {

    /**
     * 主键
     */
    private Long id;

    /**
     * 医院编号（唯一标识，如 H001）
     */
    private String hospitalId;

    /**
     * 医院名称
     */
    private String hospitalName;

    /**
     * 访问密钥 Key（第三方调用时通过请求头传递）
     */
    private String accessKey;

    /**
     * 访问密钥 Secret（第三方调用时通过请求头传递）
     */
    private String accessSecret;

    /**
     * 状态：1 启用 0 禁用
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
