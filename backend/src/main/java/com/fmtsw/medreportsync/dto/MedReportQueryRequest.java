package com.fmtsw.medreportsync.dto;

import lombok.Data;

/**
 * 报告查询请求 DTO
 * <p>
 * 第三方医院通过 serviceBillId 和/或订单时间范围查询自己医院（hospitalId 由鉴权确定）的报告。
 * 管理端列表查询复用本 DTO（hospitalId 由查询参数传入）。
 * </p>
 */
@Data
public class MedReportQueryRequest {

    /**
     * 医院编号（仅管理端列表查询使用；第三方接口由鉴权自动确定，忽略该字段）
     */
    private String hospitalId;

    /**
     * 第三方服务单号/条码号（可选，与时间范围可组合使用）
     */
    private String serviceBillId;

    /**
     * 订单（报告）时间范围-开始，格式 yyyy-MM-dd HH:mm:ss（可选）
     */
    private String startTime;

    /**
     * 订单（报告）时间范围-结束，格式 yyyy-MM-dd HH:mm:ss（可选）
     */
    private String endTime;

    /**
     * 页码（从 1 开始，默认 1）
     */
    private Integer page = 1;

    /**
     * 每页条数（默认 20）
     */
    private Integer size = 20;
}
