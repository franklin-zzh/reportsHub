package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统角色
 */
@Data
public class SysRole {

    private Long id;

    private String code;

    private String name;

    private String description;

    /**
     * 1-启用 0-禁用
     */
    private Integer status;

    /**
     * 是否内置角色，内置角色不允许删除
     */
    private Boolean builtIn;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /**
     * 角色拥有的权限列表（仅用于展示）
     */
    private List<SysPermission> permissions;
}

