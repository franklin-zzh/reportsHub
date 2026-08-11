package com.fmtsw.service;

import com.fmtsw.dto.auth.AuthUserDto;
import com.fmtsw.dto.auth.ChangePasswordRequest;
import com.fmtsw.dto.auth.LoginRequest;
import com.fmtsw.dto.auth.LoginResponse;
import com.fmtsw.dto.auth.PermissionTreeDto;
import com.fmtsw.dto.auth.RefreshTokenRequest;
import com.fmtsw.dto.auth.UpdateProfileRequest;
import com.fmtsw.entity.SysPermission;
import com.fmtsw.entity.SysUser;
import com.fmtsw.mapper.SysUserMapper;
import com.fmtsw.security.JwtTokenProvider;
import com.fmtsw.security.SecurityUtils;
import com.fmtsw.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final SysUserMapper userMapper;
    private final PermissionService permissionService;
    private final PasswordEncoder passwordEncoder;

    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        return buildLoginResponse(principal);
    }

    public LoginResponse refreshToken(RefreshTokenRequest request) {
        var claims = jwtTokenProvider.parseToken(request.getRefreshToken());
        Long userId = claims.get("uid", Long.class);
        SysUser user = userMapper.findById(userId);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        var roles = userMapper.selectRolesByUserId(user.getId());
        var permissions = userMapper.selectPermissionsByUserId(user.getId());
        UserPrincipal principal = new UserPrincipal(user, roles,
                permissions.stream()
                        .map(SysPermission::getCode)
                        .map(org.springframework.security.core.authority.SimpleGrantedAuthority::new)
                        .collect(Collectors.toSet()));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        return buildLoginResponse(principal);
    }

    public AuthUserDto currentProfile() {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal == null) {
            throw new UsernameNotFoundException("用户未登录");
        }
        return convertToDto(principal.getUser(), principal.getRoles());
    }

    public AuthUserDto updateProfile(UpdateProfileRequest request) {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal == null) {
            throw new UsernameNotFoundException("用户未登录");
        }
        SysUser user = userMapper.findById(principal.getUserId());
        if (user == null) {
          throw new UsernameNotFoundException("用户不存在");
        }
        user.setDisplayName(request.getDisplayName());
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.update(user);
        principal.setUser(user);
        return convertToDto(user, principal.getRoles());
    }

    public void changePassword(ChangePasswordRequest request) {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal == null) {
            throw new UsernameNotFoundException("用户未登录");
        }
        SysUser user = userMapper.findById(principal.getUserId());
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new IllegalArgumentException("旧密码不正确");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(java.time.LocalDateTime.now());
        userMapper.update(user);
    }

    private LoginResponse buildLoginResponse(UserPrincipal principal) {
        List<SysPermission> permissions = userMapper.selectPermissionsByUserId(principal.getUserId());
        List<String> permissionCodes = permissions.stream()
                .map(SysPermission::getCode)
                .collect(Collectors.toList());
        List<PermissionTreeDto> menus = permissionService.getPermissionTreeForUser(principal.getUserId());

        String accessToken = jwtTokenProvider.generateAccessToken(principal, permissionCodes);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        userMapper.updateLastLogin(principal.getUserId(), LocalDateTime.now());

        LoginResponse response = new LoginResponse();
        response.setToken(accessToken);
        response.setRefreshToken(refreshToken);
        response.setExpiresIn(jwtTokenProvider.getAccessTokenExpireSeconds());
        response.setRefreshExpiresIn(jwtTokenProvider.getRefreshTokenExpireSeconds());
        response.setPermissions(permissionCodes);
        response.setMenus(menus);
        response.setUser(convertToDto(principal.getUser(), principal.getRoles()));
        return response;
    }

    private AuthUserDto convertToDto(SysUser user, List<com.fmtsw.entity.SysRole> roles) {
        AuthUserDto dto = new AuthUserDto();
        BeanUtils.copyProperties(user, dto);
        dto.setRoles(roles.stream().map(role -> {
            com.fmtsw.dto.auth.RoleDto roleDto = new com.fmtsw.dto.auth.RoleDto();
            roleDto.setId(role.getId());
            roleDto.setCode(role.getCode());
            roleDto.setName(role.getName());
            return roleDto;
        }).collect(Collectors.toList()));
        return dto;
    }
}

