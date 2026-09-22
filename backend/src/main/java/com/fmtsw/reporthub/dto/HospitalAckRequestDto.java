package com.fmtsw.reporthub.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 医院 LIS 异步业务回执 DTO
 */
@Data
public class HospitalAckRequestDto {

    /** 医院唯一编号 */
    @NotBlank(message = "医院编号不能为空")
    private String hospitalCode;

    /** 医院 LIS 条码号 */
    @NotBlank(message = "条码号不能为空")
    private String barCode;

    /** 报告业务编号 (可选) */
    private String reportId;

    /** 回执状态: SUCCESS(成功入库) / REJECTED(院内校验未通过) */
    @NotBlank(message = "回执状态不能为空")
    private String ackStatus;

    /** 院内 LIS 生成的记录号/序号 (备查) */
    private String lisRecordId;

    /** 拒绝/失败原因说明 */
    private String rejectReason;

    /** 毫秒时间戳 */
    private Long timestamp;
}
