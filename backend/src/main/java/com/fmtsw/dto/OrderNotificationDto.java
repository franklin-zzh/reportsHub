package com.fmtsw.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 订单通知消息DTO
 * 用于WebSocket推送给前端的通知消息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderNotificationDto {
    
    /**
     * 通知ID（用于Redis存储的键）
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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime notificationTime;
    
    /**
     * 是否已推送
     */
    private Boolean pushed;
    
    /**
     * 创建订单通知
     */
    public static OrderNotificationDto create(Long orderId, Integer type, String typeDescription) {
        OrderNotificationDto dto = new OrderNotificationDto();
        dto.setNotificationId(generateNotificationId(orderId, type));
        dto.setOrderId(orderId);
        dto.setType(type);
        dto.setTypeDescription(typeDescription);
        dto.setMessage(String.format("订单 %d %s通知", orderId, typeDescription));
        dto.setNotificationTime(LocalDateTime.now());
        dto.setPushed(false);
        return dto;
    }
    
    /**
     * 生成通知ID
     */
    private static String generateNotificationId(Long orderId, Integer type) {
        return String.format("order_notification:%d:%d:%d", 
                orderId, type, System.currentTimeMillis());
    }
}
