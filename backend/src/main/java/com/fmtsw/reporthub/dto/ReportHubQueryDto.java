package com.fmtsw.reporthub.dto;

import lombok.Data;

import java.util.List;

/**
 * ReportHub 报告分发展板查询条件
 * <p>
 * 与旧 ReportPush 的 {@code OrderQuery} 区分：展板按 {@code hub_report} + {@code hub_delivery_target}
 * 查询，状态筛选为投递状态机字符串（PENDING / NOTIFIED / ACKED / DEAD 等），不是订单推送状态的数字编码。
 * </p>
 */
@Data
public class ReportHubQueryDto {

    /** 实验室送检单号（模糊） */
    private String sampleCodeKeyword;

    /** 样本管编码 / 医院条码（模糊） */
    private String tubeIdKeyword;

    /** 患者姓名（模糊） */
    private String nameKeyword;

    /** 所属机构名（精确） */
    private String agentName;

    /** 投递状态：PENDING / SENDING / NOTIFIED / CLAIMED / ACKED / RETRY_SCHEDULED / DEAD */
    private String deliveryStatus;

    /**
     * 数据隔离：销售角色只能查询已绑定机构（report_user_org）。
     * <p>由服务端根据当前登录用户填充，不从请求参数接收。</p>
     */
    private List<String> allowedAgents;

    private Integer page = 1;

    private Integer size = 20;
}
