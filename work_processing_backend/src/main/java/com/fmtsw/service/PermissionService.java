package com.fmtsw.service;

import com.fmtsw.dto.auth.PermissionRequest;
import com.fmtsw.dto.auth.PermissionTreeDto;
import com.fmtsw.entity.SysPermission;

import java.util.List;

public interface PermissionService {

    List<PermissionTreeDto> getPermissionTreeForUser(Long userId);

    List<PermissionTreeDto> getAllPermissionTree();

    List<SysPermission> listAll();

    SysPermission createPermission(PermissionRequest request);

    SysPermission updatePermission(PermissionRequest request);

    void deletePermission(Long id);
}

