package com.fmtsw.service.impl;


import com.fmtsw.constant.NotificationType;
import com.fmtsw.dto.OrderNotificationMessage;
import com.fmtsw.dto.YoaiOrderDetailResponse;
import com.fmtsw.service.OrderNotificationConsumer;
import com.fmtsw.service.OrderService;
import com.fmtsw.service.UnifiedCacheService;
import com.fmtsw.service.YoaiApiService;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import jakarta.annotation.PostConstruct;

@Service
@Slf4j
public class OrderNotificationConsumerImpl implements OrderNotificationConsumer {
    
    @PostConstruct
    public void init() {
        log.info("RabbitMQ消费者已注册，监听队列: {}", orderNotificationQueue);
    }


    @Autowired
    YoaiApiService yoaiApiService;

    @Autowired
    OrderService orderService;

    @Autowired
    RabbitTemplate rabbitTemplate;
    
    @Autowired
    UnifiedCacheService unifiedCacheService;
    
    @Autowired(required = false)
    private TaskScheduler taskScheduler;

    @org.springframework.beans.factory.annotation.Value("${business.rabbitmq.queue.order-notification}")
    private String orderNotificationQueue;

    public OrderNotificationConsumerImpl(YoaiApiService yoaiApiService,
                                         OrderService orderService,
                                         org.springframework.amqp.rabbit.core.RabbitTemplate rabbitTemplate,
                                         UnifiedCacheService unifiedCacheService) {
        this.yoaiApiService = yoaiApiService;
        this.orderService = orderService;
        this.rabbitTemplate = rabbitTemplate;
        this.unifiedCacheService = unifiedCacheService;
    }

    /**
     * 消费订单通知消息
     * <p>
     * 流程：
     * 1. 消费者从MQ获取消息
     * 2. 根据 orderId，构造请求，调用先声的 GET /std/order/detail 接口
     * 3. 处理响应，解析JSON，获取完整的订单数据
     * 4. 将订单数据保存或更新到数据库中
     *
     * @param message     订单通知消息
     * @param channel     RabbitMQ通道
     * @param deliveryTag 消息标签
     */
    @Override
    @RabbitListener(queues = "${business.rabbitmq.queue.order-notification}")
    public void handleOrderNotification(OrderNotificationMessage message,
                                        Channel channel,
                                        @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
                                        @Header(value = "x-retry-count", required = false) Integer retryCountHeader) {

        log.info("========== RabbitMQ消费者收到消息 ==========");
        log.info("消息内容: {}", message);
        
        // 从header获取重试次数，如果没有则为0
        int currentRetryCount = retryCountHeader != null ? retryCountHeader : 0;
        message.setRetryCount(currentRetryCount);

        String typeDesc = NotificationType.getTypeDescription(message.getType());
        log.info("接收到订单通知消息: orderId={}, type={} ({}), retryCount={}",
                message.getOrderId(), message.getType(), typeDesc, currentRetryCount);

        try {
            // 验证通知类型
            if (!NotificationType.isValidType(message.getType())) {
                log.error("无效的通知类型: orderId={}, type={}", message.getOrderId(), message.getType());
                channel.basicAck(deliveryTag, false);
                return;
            }
            // 1. 调用先声接口获取订单详情，传入消息创建时间
            YoaiOrderDetailResponse response = yoaiApiService.getOrderDetail(message.getOrderId(), message.getMessageTime());

            if (response == null || response.getData() == null) {
                log.error("获取订单详情为空: orderId={}", message.getOrderId());
                // 确认消息，避免重复消费
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 2. 保存订单详情到数据库，传入通知类型
            orderService.saveOrUpdateOrderDetail(response.getData(), message.getType());

            // 🔥 3. 订单数据更新后，同步清理相关缓存
            try {
                unifiedCacheService.syncCacheAfterOrderNotification(message.getOrderId(), message.getType());
                log.info("订单通知后缓存同步成功: orderId={}, type={} ({})", 
                        message.getOrderId(), message.getType(), typeDesc);
            } catch (Exception cacheException) {
                // 缓存同步失败不应该影响主流程，只记录错误日志
                log.error("订单通知后缓存同步失败: orderId={}, type={} ({})", 
                        message.getOrderId(), message.getType(), typeDesc, cacheException);
            }

            // 4. 确认消息处理成功
            channel.basicAck(deliveryTag, false);

            log.info("订单通知消息处理成功: orderId={}, type={} ({})",
                    message.getOrderId(), message.getType(), typeDesc);

        } catch (Exception e) {
            log.error("处理订单通知消息失败: orderId={}", message.getOrderId(), e);

            try {
                // 检查错误类型，决定是否重试
                boolean shouldRetry = shouldRetryOnError(e);

                if (!shouldRetry) {
                    log.error("遇到不可重试的错误，直接确认消息: orderId={}, error={}",
                            message.getOrderId(), e.getMessage());
                    channel.basicAck(deliveryTag, false);
                    return;
                }

                // 增加重试次数
                int nextRetryCount = currentRetryCount + 1;

                // 如果重试次数超过限制，拒绝消息并发送到死信队列
                if (nextRetryCount >= 3) {
                    log.error("订单通知消息重试次数超限，发送到死信队列: orderId={}, retryCount={}",
                            message.getOrderId(), nextRetryCount);
                    channel.basicReject(deliveryTag, false);
                } else {
                    log.info("订单通知消息处理失败，将重新发送: orderId={}, retryCount={}",
                            message.getOrderId(), nextRetryCount);

                    // 确认当前消息
                    channel.basicAck(deliveryTag, false);

                    // 重新发送消息到队列，并带上重试次数
                    resendMessageWithRetryCount(message, nextRetryCount);
                }

            } catch (IOException ioException) {
                log.error("处理消息确认失败: orderId={}", message.getOrderId(), ioException);
            }
        }
    }

    /**
     * 重新发送消息到队列，带上重试次数
     *
     * @param message    原消息
     * @param retryCount 重试次数
     */
    private void resendMessageWithRetryCount(OrderNotificationMessage message, int retryCount) {
        try {
            // 计算延迟时间（指数退避）
            long delayMillis = Math.min(1000L * (1L << (retryCount - 1)), 30000L); // 最大30秒

            log.info("将在{}ms后重新发送消息: orderId={}, retryCount={}",
                    delayMillis, message.getOrderId(), retryCount);

            // 使用Spring的TaskScheduler延迟发送，避免线程泄漏
            if (taskScheduler != null) {
                Instant executeTime = Instant.now().plusMillis(delayMillis);
                taskScheduler.schedule(() -> {
                    try {
                        rabbitTemplate.convertAndSend(orderNotificationQueue, message, messagePostProcessor -> {
                            messagePostProcessor.getMessageProperties().setHeader("x-retry-count", retryCount);
                            return messagePostProcessor;
                        });
                        log.info("重新发送消息成功: orderId={}, retryCount={}", message.getOrderId(), retryCount);
                    } catch (Exception e) {
                        log.error("重新发送消息失败: orderId={}, retryCount={}", message.getOrderId(), retryCount, e);
                    }
                }, executeTime);
            } else {
                // 如果没有TaskScheduler，使用共享的线程池（避免每次创建新的线程池导致泄漏）
                java.util.concurrent.ScheduledExecutorService sharedScheduler = 
                    java.util.concurrent.Executors.newScheduledThreadPool(1, r -> {
                        Thread t = new Thread(r, "rabbitmq-retry-scheduler");
                        t.setDaemon(true);
                        return t;
                    });
                
                sharedScheduler.schedule(() -> {
                    try {
                        rabbitTemplate.convertAndSend(orderNotificationQueue, message, messagePostProcessor -> {
                            messagePostProcessor.getMessageProperties().setHeader("x-retry-count", retryCount);
                            return messagePostProcessor;
                        });
                        log.info("重新发送消息成功: orderId={}, retryCount={}", message.getOrderId(), retryCount);
                    } catch (Exception e) {
                        log.error("重新发送消息失败: orderId={}, retryCount={}", message.getOrderId(), retryCount, e);
                    }
                }, delayMillis, java.util.concurrent.TimeUnit.MILLISECONDS);
                
                // 注意：共享线程池不应该在这里关闭，应该作为Bean管理
                // 这里只是作为fallback，建议配置TaskScheduler
                log.warn("使用临时线程池重试消息，建议配置TaskScheduler Bean以避免资源泄漏");
            }

        } catch (Exception e) {
            log.error("调度重发消息失败: orderId={}, retryCount={}", message.getOrderId(), retryCount, e);
        }
    }

    /**
     * 判断异常是否应该重试
     *
     * @param e 异常
     * @return 是否应该重试
     */
    private boolean shouldRetryOnError(Exception e) {
        // 不可重试的错误类型
        if (e instanceof IllegalArgumentException) {
            // 参数错误，订单不存在等，不重试
            return false;
        }

        if (e instanceof SecurityException) {
            // 权限错误，认证失败等，不重试
            return false;
        }

        String errorMessage = e.getMessage();
        if (errorMessage != null) {
            // 业务逻辑错误，不重试
            if (errorMessage.contains("订单状态不允许") ||
                    errorMessage.contains("业务规则") ||
                    errorMessage.contains("签名错误")) {
                return false;
            }
        }

        // 网络错误、超时等可重试
        if (e instanceof java.net.SocketTimeoutException ||
                e instanceof java.net.ConnectException ||
                e instanceof org.springframework.web.reactive.function.client.WebClientRequestException ||
                e instanceof java.util.concurrent.TimeoutException) {
            return true;
        }

        // 默认可重试（但要小心）
        return true;
    }

    /**
     * 处理死信队列消息
     * 当消息重试失败后，会进入死信队列，可以在这里进行特殊处理
     *
     * @param message     死信消息
     * @param channel     RabbitMQ通道
     * @param deliveryTag 消息标签
     */
    @RabbitListener(queues = "${business.rabbitmq.queue.order-notification}.dlq")
    @Override
    public void handleDeadLetterMessage(OrderNotificationMessage message,
                                        Channel channel,
                                        @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {

        log.error("收到死信队列消息，需要人工处理: {}", message);

        try {
            // 这里可以实现死信消息的特殊处理逻辑
            // 比如：发送邮件通知、记录到专门的错误日志表等

            // 确认消息
            channel.basicAck(deliveryTag, false);

        } catch (IOException e) {
            log.error("处理死信队列消息失败: {}", message, e);
        }
    }
}
