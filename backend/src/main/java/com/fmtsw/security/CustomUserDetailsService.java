package com.fmtsw.security;

import com.fmtsw.entity.SysPermission;
import com.fmtsw.entity.SysRole;
import com.fmtsw.entity.SysUser;
import com.fmtsw.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final SysUserMapper sysUserMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = sysUserMapper.findByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        List<SysRole> roles = sysUserMapper.selectRolesByUserId(user.getId());
        List<SysPermission> permissions = sysUserMapper.selectPermissionsByUserId(user.getId());

        Set<GrantedAuthority> authorities = permissions.stream()
                .map(SysPermission::getCode)
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());

        // 同步角色编码 -> ROLE_xxx
        roles.stream()
                .map(SysRole::getCode)
                .map(code -> code.startsWith("ROLE_") ? code : "ROLE_" + code)
                .map(SimpleGrantedAuthority::new)
                .forEach(authorities::add);

        return new UserPrincipal(user, roles, authorities);
    }
}

