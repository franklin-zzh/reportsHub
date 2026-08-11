package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色权限关联
 */
@Data
public class SysRolePermission {

    private Long id;

    private Long roleId;

    private Long permissionId;

    private LocalDateTime createdAt;
}

