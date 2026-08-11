package com.fmtsw.reportpush.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 销售用户-机构绑定（db_report_bridge.report_user_org）
 */
@Data
public class ReportUserOrg {

    private Long id;

    /** 系统用户ID（sys_user.id） */
    private Long userId;

    /** 机构名（对应 patient_database.samplelist.agent） */
    private String agentName;

    private LocalDateTime createdAt;
}
