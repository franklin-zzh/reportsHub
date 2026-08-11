package com.fmtsw.service;
/**
 * 订单通知服务
 * 负责接收订单通知并发送到MQ
 */

public interface OrderNotificationService {

    boolean processOrderNotification(Long orderId, Integer type);



}
