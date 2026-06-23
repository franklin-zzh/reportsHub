package com.fmtsw.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 用户创建/更新请求
 */
@Data
public class UserRequest {

    private Long id;

    @NotBlank(message = "用户名不能为空")
    private String username;

    private String password;

    @NotBlank(message = "姓名不能为空")
    private String displayName;

    private String email;

    private String mobile;

    @NotNull(message = "状态不能为空")
    private Integer status;

    private List<Long> roleIds;
}

