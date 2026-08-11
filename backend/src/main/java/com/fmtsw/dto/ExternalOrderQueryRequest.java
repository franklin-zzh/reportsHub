package com.fmtsw.dto;

import lombok.Data;

/**
 * 第三方标准订单查询请求
 * <p>
 * 供其他医院/外部系统查询已落库的订单列表使用。
 * 所有条件均为可选，时间格式统一为 yyyy-MM-dd HH:mm:ss。
 * </p>
 */
@Data
public class ExternalOrderQueryRequest {

    /**
     * 医院ID（用于数据隔离，若客户端配置了 allowed-hospital-ids 则必须匹配）
     */
    private String hospitalId;

    /**
     * 服务单ID
     */
    private Long serviceBillId;

    /**
     * 医院侧订单号（院内订单号）
     */
    private String hospitalOrderId;

    /**
     * 患者姓名，支持前缀模糊匹配
     */
    private String patientName;

    /**
     * 订单状态：1-已通过/可实验，2-停止检测，3-服务完成
     */
    private Integer status;

    /**
     * 订单创建开始时间，格式：yyyy-MM-dd HH:mm:ss
     */
    private String startTime;

    /**
     * 订单创建结束时间，格式：yyyy-MM-dd HH:mm:ss
     */
    private String endTime;

    /**
     * 页码，从1开始，默认1
     */
    private Integer page = 1;

    /**
     * 每页大小，默认10，最大100
     */
    private Integer size = 10;
}
