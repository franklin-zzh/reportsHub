package com.fmtsw.service.impl;

import com.fmtsw.dto.auth.UserRequest;
import com.fmtsw.entity.SysUser;
import com.fmtsw.mapper.SysUserMapper;
import com.fmtsw.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<SysUser> listUsers(String keyword) {
        return userMapper.search(keyword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysUser createUser(UserRequest request) {
        if (userMapper.findByUsername(request.getUsername()) != null) {
            throw new IllegalArgumentException("用户名已存在");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            request.setPassword(request.getUsername());
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setDisplayName(request.getDisplayName());
        user.setEmail(request.getEmail());
        user.setMobile(request.getMobile());
        user.setStatus(request.getStatus());
        user.setSuperAdmin(Boolean.FALSE);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);
        bindRoles(user.getId(), request.getRoleIds());
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysUser updateUser(UserRequest request) {
        SysUser dbUser = userMapper.findById(request.getId());
        if (dbUser == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        dbUser.setDisplayName(request.getDisplayName());
        dbUser.setEmail(request.getEmail());
        dbUser.setMobile(request.getMobile());
        dbUser.setStatus(request.getStatus());
        dbUser.setUpdatedAt(LocalDateTime.now());
        if (StringUtils.hasText(request.getPassword())) {
            dbUser.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        userMapper.update(dbUser);
        bindRoles(dbUser.getId(), request.getRoleIds());
        return dbUser;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long id) {
        SysUser dbUser = userMapper.findById(id);
        if (dbUser == null) {
            return;
        }
        if (Boolean.TRUE.equals(dbUser.getSuperAdmin())) {
            throw new IllegalArgumentException("超级管理员不可删除");
        }
        userMapper.deleteUserRoles(id);
        userMapper.deleteById(id);
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        userMapper.deleteUserRoles(userId);
        if (CollectionUtils.isEmpty(roleIds)) {
            return;
        }
        roleIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .forEach(roleId -> userMapper.insertUserRole(userId, roleId));
    }
}

