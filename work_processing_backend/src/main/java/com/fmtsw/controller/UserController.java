package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.auth.UserRequest;
import com.fmtsw.entity.SysUser;
import com.fmtsw.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:user:read')")
    public ApiResponse<List<SysUser>> list(@RequestParam(value = "keyword", required = false) String keyword) {
        List<SysUser> users = userService.listUsers(keyword);
        users.forEach(user -> user.setPassword(null));
        return ApiResponse.success(users);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:user:create')")
    public ApiResponse<SysUser> create(@Valid @RequestBody UserRequest request) {
        SysUser user = userService.createUser(request);
        user.setPassword(null);
        return ApiResponse.success(user);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:update')")
    public ApiResponse<SysUser> update(@PathVariable Long id, @Valid @RequestBody UserRequest request) {
        request.setId(id);
        SysUser user = userService.updateUser(request);
        user.setPassword(null);
        return ApiResponse.success(user);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:delete')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.deleteUser(id);
        return ApiResponse.success();
    }
}

