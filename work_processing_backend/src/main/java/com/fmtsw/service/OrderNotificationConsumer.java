package com.fmtsw.service;


import com.fmtsw.dto.OrderNotificationMessage;
import com.rabbitmq.client.Channel;


/**
 * 订单通知消息消费者
 * 模块2：作为消费者，从MQ取出通知，然后调用先声的订单详情接口，获取完整数据并保存到数据库
 */
public interface OrderNotificationConsumer {
    void handleOrderNotification(OrderNotificationMessage message, Channel channel, long deliveryTag, Integer retryCountHeader);
    void handleDeadLetterMessage(OrderNotificationMessage message, Channel channel, long deliveryTag);
}
