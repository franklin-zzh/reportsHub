package com.fmtsw.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ配置类
 */
@Configuration
@Slf4j
public class RabbitMqConfig {

    @Value("${business.rabbitmq.queue.order-notification}")
    private String orderNotificationQueue;
    
    @Value("${spring.rabbitmq.listener.simple.concurrency:3}")
    private int listenerConcurrency;
    
    @Value("${spring.rabbitmq.listener.simple.max-concurrency:-1}")
    private int listenerMaxConcurrency;
    
    @Value("${spring.rabbitmq.listener.simple.prefetch:1}")
    private int listenerPrefetch;

    /**
     * 订单通知队列
     */
    @Bean
    public Queue orderNotificationQueue() {
        return QueueBuilder
                .durable(orderNotificationQueue)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", orderNotificationQueue + ".dlq")
                .build();
    }

    /**
     * 死信队列
     */
    @Bean
    public Queue orderNotificationDeadLetterQueue() {
        return QueueBuilder
                .durable(orderNotificationQueue + ".dlq")
                .build();
    }

    /**
     * 创建配置了JSR310支持的Jackson消息转换器
     */
    private Jackson2JsonMessageConverter createJsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    /**
     * RabbitTemplate配置
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(createJsonMessageConverter());
        template.setMandatory(true);
        
        // 设置确认回调
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                log.error("消息发送失败: correlationData={}, cause={}", correlationData, cause);
            }
        });
        
        // 设置返回回调
        template.setReturnsCallback(returned -> {
            log.error("消息被退回: replyCode={}, replyText={}, exchange={}, routingKey={}, message={}",
                    returned.getReplyCode(), returned.getReplyText(), returned.getExchange(),
                    returned.getRoutingKey(), returned.getMessage());
        });
        
        return template;
    }

    /**
     * 监听器容器工厂配置
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(createJsonMessageConverter());
        // 设置手动确认模式，与Consumer中的手动确认逻辑一致
        factory.setAcknowledgeMode(org.springframework.amqp.core.AcknowledgeMode.MANUAL);
        int concurrency = Math.max(listenerConcurrency, 1);
        factory.setConcurrentConsumers(concurrency);
        if (listenerMaxConcurrency > 0) {
            factory.setMaxConcurrentConsumers(Math.max(listenerMaxConcurrency, concurrency));
        } else {
            factory.setMaxConcurrentConsumers(Integer.MAX_VALUE);
        }
        factory.setPrefetchCount(Math.max(listenerPrefetch, 1));
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
