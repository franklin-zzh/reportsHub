package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户角色关联
 */
@Data
public class SysUserRole {

    private Long id;

    private Long userId;

    private Long roleId;

    private LocalDateTime createdAt;
}

