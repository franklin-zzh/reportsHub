package com.fmtsw.reportpush.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 机构-医院编号映射请求
 */
@Data
public class HospitalRequest {

    private Long id;

    /** 医院编号（如 H001，RustFS 桶内目录名） */
    @NotBlank(message = "医院编号不能为空")
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._-]{0,62}$", message = "医院编号格式不正确（字母/数字/._-，2~64 位）")
    private String hospitalId;

    /** 机构名（对应 samplelist.agent） */
    @NotBlank(message = "机构名不能为空")
    private String agentName;

    /** 备注 */
    private String remark;
}
