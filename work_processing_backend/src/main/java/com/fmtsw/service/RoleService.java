package com.fmtsw.service;

import com.fmtsw.dto.auth.RoleRequest;
import com.fmtsw.entity.SysRole;

import java.util.List;

public interface RoleService {

    List<SysRole> listRoles();

    SysRole createRole(RoleRequest request);

    SysRole updateRole(RoleRequest request);

    void deleteRole(Long id);
}

