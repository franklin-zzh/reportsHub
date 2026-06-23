package com.fmtsw.mapper;

import com.fmtsw.entity.SysPermission;
import com.fmtsw.entity.SysRole;
import com.fmtsw.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUserMapper {

    SysUser findByUsername(@Param("username") String username);

    SysUser findById(@Param("id") Long id);

    List<SysUser> search(@Param("keyword") String keyword);

    int insert(SysUser user);

    int update(SysUser user);

    int deleteById(@Param("id") Long id);

    long countAll();

    int updateLastLogin(@Param("id") Long id, @Param("lastLoginAt") LocalDateTime lastLoginAt);

    List<SysRole> selectRolesByUserId(@Param("userId") Long userId);

    List<SysPermission> selectPermissionsByUserId(@Param("userId") Long userId);

    int deleteUserRoles(@Param("userId") Long userId);

    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);
    
    /**
     * 批量根据用户名查询用户
     */
    List<SysUser> findByUsernames(@Param("usernames") List<String> usernames);
}

