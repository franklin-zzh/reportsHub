package com.fmtsw.mapper;

import com.fmtsw.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysPermissionMapper {

    SysPermission findById(@Param("id") Long id);

    SysPermission findByCode(@Param("code") String code);

    List<SysPermission> findAll();

    List<SysPermission> findByType(@Param("type") String type);

    List<SysPermission> findByParentId(@Param("parentId") Long parentId);

    int insert(SysPermission permission);

    int update(SysPermission permission);

    int deleteById(@Param("id") Long id);

    long countAll();
}

