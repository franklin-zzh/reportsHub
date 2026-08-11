package com.fmtsw.reportpush.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 销售用户-机构绑定展示（联 sys_user）
 */
@Data
public class UserOrgDto {

    private Long id;

    private Long userId;

    private String username;

    private String displayName;

    private String agentName;

    private LocalDateTime createdAt;
}
