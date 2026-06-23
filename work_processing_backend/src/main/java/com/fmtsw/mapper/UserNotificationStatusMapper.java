package com.fmtsw.mapper;

import com.fmtsw.entity.UserNotificationStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserNotificationStatusMapper {

    /**
     * 根据用户ID和通知ID查找状态
     */
    UserNotificationStatus findByUserAndNotification(
            @Param("userId") Long userId,
            @Param("notificationId") String notificationId
    );

    /**
     * 插入或更新用户通知状态（ON DUPLICATE KEY UPDATE）
     */
    int insertOrUpdate(UserNotificationStatus status);

    /**
     * 标记通知为已读
     */
    int markAsRead(
            @Param("userId") Long userId,
            @Param("notificationId") String notificationId,
            @Param("readAt") LocalDateTime readAt
    );

    /**
     * 标记通知为隐藏
     */
    int markAsHidden(
            @Param("userId") Long userId,
            @Param("notificationId") String notificationId,
            @Param("hiddenAt") LocalDateTime hiddenAt
    );

    /**
     * 标记用户所有通知为已读
     */
    int markAllAsRead(
            @Param("userId") Long userId,
            @Param("readAt") LocalDateTime readAt
    );

    /**
     * 标记用户所有通知为隐藏
     */
    int markAllAsHidden(
            @Param("userId") Long userId,
            @Param("hiddenAt") LocalDateTime hiddenAt
    );

    /**
     * 查询用户未隐藏的通知ID列表（包括已读和未读）
     */
    List<String> findVisibleNotificationIds(@Param("userId") Long userId);

    /**
     * 查询用户未读且未隐藏的通知ID列表（用于推送历史通知）
     */
    List<String> findUnreadNotificationIds(@Param("userId") Long userId);

    /**
     * 查询用户已隐藏的通知ID列表
     */
    List<String> findHiddenNotificationIds(@Param("userId") Long userId);

    /**
     * 删除用户的所有通知状态（用于清理）
     */
    int deleteByUserId(@Param("userId") Long userId);
}

