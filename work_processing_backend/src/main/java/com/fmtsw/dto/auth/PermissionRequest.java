package com.fmtsw.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 权限创建/更新请求
 */
@Data
public class PermissionRequest {

    private Long id;

    private Long parentId;

    @NotBlank(message = "权限名称不能为空")
    private String name;

    @NotBlank(message = "权限编码不能为空")
    private String code;

    @NotBlank(message = "权限类型不能为空")
    private String type;

    private String routePath;

    private String component;

    private String icon;

    private String method;

    private Integer sort;

    private Boolean hidden;

    @NotNull(message = "状态不能为空")
    private Integer status;

    private String description;
}

