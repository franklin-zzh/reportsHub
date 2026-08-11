package com.fmtsw.reportpush.dto;

import lombok.Data;

import java.util.List;

/**
 * 订单查询条件（对应 patient_database.samplelist）
 */
@Data
public class OrderQuery {

    /**
     * 销售姓名（精确）
     */
    private String seller;

    /**
     * 机构名（精确）
     */
    private String agentName;

    /**
     * 姓名关键字（模糊）
     */
    private String nameKeyword;

    /**
     * 采样编码关键字（模糊）
     */
    private String sampleCodeKeyword;

    /**
     * 到达日期起始（yyyy-MM-dd，与 arrive_date 字符串比较）
     */
    private String startDate;

    /**
     * 到达日期结束（yyyy-MM-dd）
     */
    private String endDate;

    /**
     * 数据隔离：销售角色只能查询这些机构（为空表示不限制）
     */
    private List<String> agentList;

    /**
     * 推送状态筛选（0 未上传 1 已上传 2 推送成功 3 推送失败）；为空表示不限
     */
    private Integer status;

    /**
     * 限制采样编码在指定集合内（状态筛选用）
     */
    private List<String> sampleCodeList;

    /**
     * 排除采样编码（未上传 = NOT IN 已有记录）
     */
    private List<String> excludedSampleCodeList;

    private Integer page = 1;

    private Integer size = 20;

    /**
     * 计算后的分页偏移量
     */
    private Integer offset;
}
