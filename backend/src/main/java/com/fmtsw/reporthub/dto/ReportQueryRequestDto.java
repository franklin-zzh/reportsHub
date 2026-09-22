package com.fmtsw.reporthub.dto;

import lombok.Data;

/**
 * 医院主动拉取 (Pull) 报告请求 DTO
 */
@Data
public class ReportQueryRequestDto {

    /** 医院 LIS 条码号 (样本管编码) */
    private String barCode;

    /** 院内原始单号 */
    private String orderCode;

    /** 送检开始时间 (yyyy-MM-dd HH:mm:ss) */
    private String startTime;

    /** 送检结束时间 (yyyy-MM-dd HH:mm:ss) */
    private String endTime;

    private Integer page = 1;

    private Integer size = 20;
}
