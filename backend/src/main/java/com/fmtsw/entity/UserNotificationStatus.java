package com.fmtsw.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户通知状态表实体
 */
@Data
public class UserNotificationStatus {

    /**
     * 主键
     */
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 通知ID（关联 sys_order_notification.notification_id）
     */
    private String notificationId;

    /**
     * 是否已读：1-已读，0-未读
     */
    private Integer isRead;

    /**
     * 是否隐藏：1-已隐藏（用户删除），0-显示
     */
    private Integer isHidden;

    /**
     * 阅读时间
     */
    private LocalDateTime readAt;

    /**
     * 隐藏时间
     */
    private LocalDateTime hiddenAt;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}

