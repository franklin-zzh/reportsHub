package com.fmtsw.reportpush.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 销售用户-机构绑定请求
 */
@Data
public class UserOrgBindingRequest {

    /** 系统用户ID */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 机构名（对应 samplelist.agent） */
    @NotBlank(message = "机构名不能为空")
    private String agentName;
}
