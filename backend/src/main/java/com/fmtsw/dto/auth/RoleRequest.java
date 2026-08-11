package com.fmtsw.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 角色创建/更新请求
 */
@Data
public class RoleRequest {

    private Long id;

    @NotBlank(message = "角色编码不能为空")
    private String code;

    @NotBlank(message = "角色名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "状态不能为空")
    private Integer status;

    private List<Long> permissionIds;
}

