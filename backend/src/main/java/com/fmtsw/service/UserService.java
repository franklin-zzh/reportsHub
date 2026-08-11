package com.fmtsw.service;

import com.fmtsw.dto.auth.UserRequest;
import com.fmtsw.entity.SysUser;

import java.util.List;

public interface UserService {

    List<SysUser> listUsers(String keyword);

    SysUser createUser(UserRequest request);

    SysUser updateUser(UserRequest request);

    void deleteUser(Long id);
}

