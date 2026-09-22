package com.fmtsw.reporthub.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投递尝试审计明细表实体 (db_report_bridge.hub_delivery_attempt)
 */
@Data
public class HubDeliveryAttempt {

    private Long id;

    /** 关联 hub_delivery_target.id */
    private Long targetId;

    /** 尝试序号 (1, 2, 3...) */
    private Integer attemptSeq;

    /** 请求完整 URL */
    private String requestUrl;

    /** 请求头快照 (JSON/文本) */
    private String requestHeaders;

    /** 请求体快照 */
    private String requestPayload;

    /** 响应 HTTP 状态码 */
    private Integer responseCode;

    /** 响应内容快照 */
    private String responsePayload;

    /** 耗时 (毫秒) */
    private Long costMs;

    /** 错误堆栈摘要 */
    private String errorMessage;

    private LocalDateTime createdAt;
}
