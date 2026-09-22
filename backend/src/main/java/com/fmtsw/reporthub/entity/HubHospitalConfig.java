package com.fmtsw.reporthub.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 医院档案与分发策略配置实体 (db_report_bridge.hub_hospital_config)
 */
@Data
public class HubHospitalConfig {

    private Long id;

    /** 医院唯一编号 (如 HOSP_001) */
    private String hospitalId;

    /** 医院名称 */
    private String hospitalName;

    /** 对应 samplelist 中的机构名 (agent) */
    private String agentName;

    /** 分发模式: PUSH(主动推) / PULL(医院拉) / AGENT(前置机) */
    private String dispatchMode;

    /** 医院 Webhook 接收地址 */
    private String pushUrl;

    /** 单次调用超时(秒) */
    private Integer pushTimeoutSec;

    /** 最大退避重试次数 */
    private Integer maxRetries;

    /** 鉴权策略: HMAC_SHA256 / SIMPLE_KEY / TOKEN */
    private String authPolicy;

    /** 医院身份 AppKey */
    private String appKey;

    /** 医院通信 Secret */
    private String appSecret;

    /** IP白名单 */
    private String ipWhitelist;

    /** 状态: 1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
