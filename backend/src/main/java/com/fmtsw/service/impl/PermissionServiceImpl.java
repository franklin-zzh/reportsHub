package com.fmtsw.service.impl;

import com.fmtsw.dto.auth.PermissionRequest;
import com.fmtsw.dto.auth.PermissionTreeDto;
import com.fmtsw.entity.SysPermission;
import com.fmtsw.mapper.SysPermissionMapper;
import com.fmtsw.mapper.SysUserMapper;
import com.fmtsw.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final SysPermissionMapper permissionMapper;
    private final SysUserMapper userMapper;

    @Override
    public List<PermissionTreeDto> getPermissionTreeForUser(Long userId) {
        List<SysPermission> permissions = userMapper.selectPermissionsByUserId(userId);
        return buildTree(permissions);
    }

    @Override
    public List<PermissionTreeDto> getAllPermissionTree() {
        List<SysPermission> permissions = permissionMapper.findAll();
        return buildTree(permissions);
    }

    @Override
    public List<SysPermission> listAll() {
        return permissionMapper.findAll();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysPermission createPermission(PermissionRequest request) {
        SysPermission permission = new SysPermission();
        BeanUtils.copyProperties(request, permission);
        permission.setCreatedAt(LocalDateTime.now());
        permission.setUpdatedAt(LocalDateTime.now());
        permissionMapper.insert(permission);
        return permission;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysPermission updatePermission(PermissionRequest request) {
        SysPermission permission = permissionMapper.findById(request.getId());
        if (permission == null) {
            throw new IllegalArgumentException("权限不存在");
        }
        BeanUtils.copyProperties(request, permission, "id", "createdAt");
        permission.setUpdatedAt(LocalDateTime.now());
        permissionMapper.update(permission);
        return permission;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePermission(Long id) {
        permissionMapper.deleteById(id);
    }

    private List<PermissionTreeDto> buildTree(List<SysPermission> permissions) {
        if (CollectionUtils.isEmpty(permissions)) {
            return Collections.emptyList();
        }
        Map<Long, PermissionTreeDto> dtoMap = new LinkedHashMap<>();
        for (SysPermission permission : permissions) {
            PermissionTreeDto dto = new PermissionTreeDto();
            dto.setId(permission.getId());
            dto.setParentId(permission.getParentId());
            dto.setName(permission.getName());
            dto.setCode(permission.getCode());
            dto.setType(permission.getType());
            dto.setRoutePath(permission.getRoutePath());
            dto.setComponent(permission.getComponent());
            dto.setIcon(permission.getIcon());
            dto.setHidden(Boolean.TRUE.equals(permission.getHidden()));
            dto.setSort(permission.getSort());
            dtoMap.put(permission.getId(), dto);
        }

        List<PermissionTreeDto> roots = new ArrayList<>();
        dtoMap.values().forEach(node -> {
            if (node.getParentId() == null || node.getParentId() == 0) {
                roots.add(node);
            } else {
                PermissionTreeDto parent = dtoMap.get(node.getParentId());
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    roots.add(node);
                }
            }
        });

        Comparator<PermissionTreeDto> comparator = Comparator
                .comparing((PermissionTreeDto o) -> Optional.ofNullable(o.getSort()).orElse(0))
                .thenComparing(PermissionTreeDto::getId);

        dtoMap.values().forEach(node -> node.getChildren().sort(comparator));
        roots.sort(comparator);
        return roots;
    }
}

