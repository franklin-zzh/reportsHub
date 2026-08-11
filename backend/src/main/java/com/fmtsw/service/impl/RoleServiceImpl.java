package com.fmtsw.service.impl;

import com.fmtsw.dto.auth.RoleRequest;
import com.fmtsw.entity.SysRole;
import com.fmtsw.mapper.SysRoleMapper;
import com.fmtsw.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final SysRoleMapper roleMapper;

    @Override
    public List<SysRole> listRoles() {
        List<SysRole> list = roleMapper.findAll();
        if (CollectionUtils.isEmpty(list)) {
            return list;
        }
        list.forEach(role -> role.setPermissions(roleMapper.selectPermissionsByRoleId(role.getId())));
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysRole createRole(RoleRequest request) {
        if (roleMapper.findByCode(request.getCode()) != null) {
            throw new IllegalArgumentException("角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setCode(request.getCode());
        role.setName(request.getName());
        role.setDescription(request.getDescription());
        role.setStatus(request.getStatus());
        role.setBuiltIn(Boolean.FALSE);
        role.setCreatedAt(LocalDateTime.now());
        role.setUpdatedAt(LocalDateTime.now());
        roleMapper.insert(role);

        bindPermissions(role.getId(), request.getPermissionIds());
        role.setPermissions(roleMapper.selectPermissionsByRoleId(role.getId()));
        return role;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysRole updateRole(RoleRequest request) {
        SysRole dbRole = roleMapper.findById(request.getId());
        if (dbRole == null) {
            throw new IllegalArgumentException("角色不存在");
        }
        dbRole.setName(request.getName());
        dbRole.setDescription(request.getDescription());
        dbRole.setStatus(request.getStatus());
        dbRole.setUpdatedAt(LocalDateTime.now());
        roleMapper.update(dbRole);

        if (Boolean.TRUE.equals(dbRole.getBuiltIn())) {
            throw new IllegalArgumentException("内置角色不可修改权限");
        }
        bindPermissions(dbRole.getId(), request.getPermissionIds());
        dbRole.setPermissions(roleMapper.selectPermissionsByRoleId(dbRole.getId()));
        return dbRole;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        SysRole dbRole = roleMapper.findById(id);
        if (dbRole == null) {
            return;
        }
        if (Boolean.TRUE.equals(dbRole.getBuiltIn())) {
            throw new IllegalArgumentException("内置角色不可删除");
        }
        roleMapper.deleteRolePermissions(id);
        roleMapper.deleteById(id);
    }

    private void bindPermissions(Long roleId, java.util.List<Long> permissionIds) {
        roleMapper.deleteRolePermissions(roleId);
        if (CollectionUtils.isEmpty(permissionIds)) {
            return;
        }
        permissionIds.stream()
                .filter(java.util.Objects::nonNull)
                .forEach(permissionId -> roleMapper.insertRolePermission(roleId, permissionId));
    }
}

