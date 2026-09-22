package com.fmtsw.reporthub.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 医院档案与分发策略维护 DTO
 */
@Data
public class HospitalConfigDto {

    private Long id;

    @NotBlank(message = "医院编号不能为空")
    private String hospitalId;

    @NotBlank(message = "医院名称不能为空")
    private String hospitalName;

    @NotBlank(message = "机构名称不能为空")
    private String agentName;

    private String dispatchMode = "PUSH";

    private String pushUrl;

    private Integer pushTimeoutSec = 5;

    private Integer maxRetries = 4;

    private String authPolicy = "HMAC_SHA256";

    private String appKey;

    private String appSecret;

    private String ipWhitelist = "*";

    private Integer status = 1;

    private String remark;
}
