package com.fmtsw.dto.auth;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 登录后返回的用户信息
 */
@Data
public class AuthUserDto {

    private Long id;

    private String username;

    private String displayName;

    private String email;

    private String mobile;

    private Boolean superAdmin;

    private Integer status;

    private LocalDateTime lastLoginAt;

    private List<RoleDto> roles;
}

