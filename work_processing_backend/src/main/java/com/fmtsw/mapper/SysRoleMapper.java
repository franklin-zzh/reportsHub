package com.fmtsw.mapper;

import com.fmtsw.entity.SysPermission;
import com.fmtsw.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysRoleMapper {

    SysRole findById(@Param("id") Long id);

    SysRole findByCode(@Param("code") String code);

    List<SysRole> findAll();

    int insert(SysRole role);

    int update(SysRole role);

    int deleteById(@Param("id") Long id);

    long countAll();

    List<SysPermission> selectPermissionsByRoleId(@Param("roleId") Long roleId);

    int deleteRolePermissions(@Param("roleId") Long roleId);

    int insertRolePermission(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);
}

