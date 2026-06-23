package com.fmtsw.security;

import com.fmtsw.entity.SysRole;
import com.fmtsw.entity.SysUser;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * 自定义用户详情
 */
public class UserPrincipal implements UserDetails {

    private SysUser user;
    private final List<SysRole> roles;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(SysUser user,
                         List<SysRole> roles,
                         Collection<? extends GrantedAuthority> authorities) {
        this.user = user;
        this.roles = roles;
        this.authorities = authorities;
    }

    public Long getUserId() {
        return user.getId();
    }

    public SysUser getUser() {
        return user;
    }

    public void setUser(SysUser user) {
        this.user = user;
    }

    public List<SysRole> getRoles() {
        return roles;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return user.getStatus() != null && user.getStatus() == 1;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return user.getStatus() != null && user.getStatus() == 1;
    }
}

