package com.fmtsw.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 当前用户修改基础信息请求
 */
@Data
public class UpdateProfileRequest {

    @Size(max = 50, message = "姓名长度不能超过50个字符")
    private String displayName;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过100个字符")
    private String email;

    @Size(max = 20, message = "手机号长度不能超过20个字符")
    private String mobile;
}


