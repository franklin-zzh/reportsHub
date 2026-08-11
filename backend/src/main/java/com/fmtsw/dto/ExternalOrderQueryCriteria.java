package com.fmtsw.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 第三方订单查询内部条件对象
 * <p>
 * 由 {@link ExternalOrderQueryRequest} 解析后生成，供 Mapper 层使用。
 * </p>
 */
@Data
public class ExternalOrderQueryCriteria {

    /**
     * 医院ID
     */
    private String hospitalId;

    /**
     * 服务单ID
     */
    private Long serviceBillId;

    /**
     * 医院侧订单号
     */
    private String hospitalOrderId;

    /**
     * 患者姓名前缀
     */
    private String patientName;

    /**
     * 订单状态
     */
    private Integer status;

    /**
     * 创建开始时间
     */
    private LocalDateTime startTime;

    /**
     * 创建结束时间
     */
    private LocalDateTime endTime;

    /**
     * 当按 hospitalOrderId 查询时，对应的 serviceBillId 列表
     */
    private List<Long> serviceBillIdsByHospitalOrderId;

    /**
     * 页码偏移量
     */
    private int offset;

    /**
     * 每页大小
     */
    private int size;
}
