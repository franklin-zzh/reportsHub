package com.fmtsw.service.impl;

import com.fmtsw.constant.NotificationType;
import com.fmtsw.dto.OrderNotificationMessage;
import com.fmtsw.service.OrderNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class OrderNotificationServiceImpl implements OrderNotificationService {


    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Value("${business.rabbitmq.queue.order-notification}")
    private String orderNotificationQueue;

    public OrderNotificationServiceImpl(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * 处理订单通知
     * 实现幂等性控制，避免重复消息
     *
     * @param orderId 订单ID
     * @param type    通知类型
     * @return 处理结果
     */
    @Override
    public boolean processOrderNotification(Long orderId, Integer type) {
        // 参数校验
        if (orderId == null || type == null) {
            log.error("参数校验失败: orderId={}, type={}", orderId, type);
            return false;
        }
        
        String typeDesc = NotificationType.getTypeDescription(type);
        log.info("处理订单通知: orderId={}, type={} ({})", orderId, type, typeDesc);

        // 验证通知类型
        if (!NotificationType.isValidType(type)) {
            log.error("无效的通知类型: orderId={}, type={}", orderId, type);
            return false;
        }

        try {
            // 构建消息对象
            OrderNotificationMessage message = new OrderNotificationMessage(orderId, type);

            // 发送消息到RabbitMQ
            rabbitTemplate.convertAndSend(orderNotificationQueue, message);

            log.info("订单通知消息发送成功: orderId={}, type={} ({})", orderId, type, typeDesc);
            return true;

        } catch (Exception e) {
            log.error("订单通知消息发送失败: orderId={}, type={} ({})", orderId, type, typeDesc, e);
            return false;
        }
    }


}
