package com.fmtsw.mapper;

import com.fmtsw.entity.OrderNotification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderNotificationMapper {

    /**
     * 根据通知ID查找
     */
    OrderNotification findByNotificationId(@Param("notificationId") String notificationId);

    /**
     * 插入通知
     */
    int insert(OrderNotification notification);

    /**
     * 查询所有通知（按时间倒序）
     */
    List<OrderNotification> findAll();

    /**
     * 根据通知ID列表查询通知
     */
    List<OrderNotification> findByIds(@Param("notificationIds") List<String> notificationIds);

    /**
     * 根据订单ID查询通知
     */
    List<OrderNotification> findByOrderId(@Param("orderId") Long orderId);
}

