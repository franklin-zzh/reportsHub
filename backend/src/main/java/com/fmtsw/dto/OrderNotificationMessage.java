package com.fmtsw.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

/**
 * 订单通知消息DTO
 * 用于RabbitMQ消息传递
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderNotificationMessage {
    
    /**
     * 订单ID
     */
    private Long orderId;
    
    /**
     * 通知类型
     */
    private Integer type;
    
    /**
     * 消息创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime messageTime;
    
    /**
     * 重试次数
     */
    private Integer retryCount;
    
    public OrderNotificationMessage(Long orderId, Integer type) {
        this.orderId = orderId;
        this.type = type;
        this.messageTime = LocalDateTime.now();
        this.retryCount = 0;
    }
}
