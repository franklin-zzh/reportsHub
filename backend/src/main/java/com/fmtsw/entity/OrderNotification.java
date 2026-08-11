package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单通知主表实体
 */
@Data
public class OrderNotification {

    /**
     * 主键
     */
    private Long id;

    /**
     * 通知唯一标识（用于前端去重）
     */
    private String notificationId;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 通知类型：1-新增，2-修改
     */
    private Integer type;

    /**
     * 通知类型描述
     */
    private String typeDescription;

    /**
     * 通知消息
     */
    private String message;

    /**
     * 通知时间
     */
    private LocalDateTime notificationTime;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}

