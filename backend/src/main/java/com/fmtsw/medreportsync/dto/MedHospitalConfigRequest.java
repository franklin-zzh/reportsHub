package com.fmtsw.medreportsync.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 医院配置请求 DTO（管理端维护第三方医院）
 */
@Data
public class MedHospitalConfigRequest {

    /**
     * 主键（更新时必填）
     */
    private Long id;

    /**
     * 医院编号（唯一，如 H001）
     */
    @NotBlank(message = "医院编号不能为空")
    private String hospitalId;

    /**
     * 医院名称
     */
    @NotBlank(message = "医院名称不能为空")
    private String hospitalName;

    /**
     * 访问密钥 Key（为空时由服务端自动生成）
     */
    private String accessKey;

    /**
     * 访问密钥 Secret（为空时由服务端自动生成）
     */
    private String accessSecret;

    /**
     * 状态：1 启用 0 禁用（默认启用）
     */
    private Integer status = 1;

    /**
     * 备注
     */
    private String remark;
}
