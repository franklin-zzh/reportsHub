package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.auth.PermissionRequest;
import com.fmtsw.dto.auth.PermissionTreeDto;
import com.fmtsw.entity.SysPermission;
import com.fmtsw.service.PermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('system:permission:read')")
    public ApiResponse<List<PermissionTreeDto>> tree() {
        return ApiResponse.success(permissionService.getAllPermissionTree());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('system:permission:read')")
    public ApiResponse<List<SysPermission>> list() {
        return ApiResponse.success(permissionService.listAll());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:permission:create')")
    public ApiResponse<SysPermission> create(@Valid @RequestBody PermissionRequest request) {
        return ApiResponse.success(permissionService.createPermission(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:permission:update')")
    public ApiResponse<SysPermission> update(@PathVariable Long id, @Valid @RequestBody PermissionRequest request) {
        request.setId(id);
        return ApiResponse.success(permissionService.updatePermission(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:permission:delete')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        permissionService.deletePermission(id);
        return ApiResponse.success();
    }
}

