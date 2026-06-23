package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 检测项目表，存储订单包含的检测项目信息
 */
@Data
public class ServiceItem {
    
    /**
     * 检测项目自增ID
     */
    private Long itemId;
    
    /**
     * 关联的服务单ID
     */
    private Long serviceBillId;
    
    /**
     * 检测编码，标识具体的检测项目
     */
    private String limsTestCode;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
}
