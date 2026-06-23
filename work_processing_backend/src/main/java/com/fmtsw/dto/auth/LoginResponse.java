package com.fmtsw.dto.auth;

import lombok.Data;

import java.util.List;

/**
 * 登录响应
 */
@Data
public class LoginResponse {

    private String token;

    private String refreshToken;

    private long expiresIn;

    private long refreshExpiresIn;

    private AuthUserDto user;

    private List<String> permissions;

    private List<PermissionTreeDto> menus;
}

