package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.auth.AuthUserDto;
import com.fmtsw.dto.auth.ChangePasswordRequest;
import com.fmtsw.dto.auth.LoginRequest;
import com.fmtsw.dto.auth.LoginResponse;
import com.fmtsw.dto.auth.PermissionTreeDto;
import com.fmtsw.dto.auth.RefreshTokenRequest;
import com.fmtsw.dto.auth.UpdateProfileRequest;
import com.fmtsw.security.SecurityUtils;
import com.fmtsw.service.AuthService;
import com.fmtsw.service.PermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;
    private final PermissionService permissionService;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.success(authService.refreshToken(request));
    }

    @GetMapping("/me")
    public ApiResponse<AuthUserDto> profile() {
        return ApiResponse.success(authService.currentProfile());
    }

    @PutMapping("/me")
    public ApiResponse<AuthUserDto> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success(authService.updateProfile(request));
    }

    @GetMapping("/menus")
    public ApiResponse<List<PermissionTreeDto>> myMenus() {
        Long userId = SecurityUtils.getCurrentUserId();
        return ApiResponse.success(permissionService.getPermissionTreeForUser(userId));
    }



    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.success();
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.success();
    }
}

