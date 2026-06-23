package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户表
 */
@Data
public class SysUser {

    private Long id;

    private String username;

    private String password;

    private String displayName;

    private String email;

    private String mobile;

    /**
     * 账号状态：1-启用 0-禁用
     */
    private Integer status;

    /**
     * 是否为超级管理员
     */
    private Boolean superAdmin;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

