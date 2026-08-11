package com.fmtsw.reportpush.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 机构-医院编号映射（db_report_bridge.report_hospital）
 * <p>
 * 本地订单库只有机构名（agent），此表为其分配医院编号（hospitalId），
 * 作为 RustFS 独立桶 fmt-report-push 内的目录分类。
 * </p>
 */
@Data
public class ReportHospital {

    private Long id;

    /** 医院编号（如 H001，桶内目录名） */
    private String hospitalId;

    /** 机构名（对应 patient_database.samplelist.agent） */
    private String agentName;

    /** 备注 */
    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
