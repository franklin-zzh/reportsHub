package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 扩展字段表，存储订单的额外信息
 */
@Data
public class ExpFields {
    
    /**
     * 扩展字段自增ID
     */
    private Long expId;
    
    /**
     * 关联的服务单ID
     */
    private Long serviceBillId;
    
    /**
     * 医生名称
     */
    private String doctorName;
    
    /**
     * 科室名称
     */
    private String departmentName;
    
    /**
     * 是否赠品订单：0-否 1-是
     */
    private Integer isGift;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
}
