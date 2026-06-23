package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 订单主表，存储订单的基本信息
 */
@Data
public class ServiceBill {
    
    /**
     * 服务单ID，订单的唯一标识
     */
    private Long serviceBillId;
    
    /**
     * 患者姓名
     */
    private String patientName;
    
    /**
     * 性别：1-男 2-女
     */
    private Integer sex;
    
    /**
     * 临床信息描述
     */
    private String clinicalInfo;
    
    /**
     * 临床信息数据（可能是结构化数据）
     */
    private String clinicalInfoData;
    
    /**
     * 患者出生年月日
     */
    private LocalDateTime timeBirthday;
    
    /**
     * 订单状态：1-已通过，状态正常可实验 2-停止检测，订单终止 3-服务完成
     */
    private Integer status;
    
    /**
     * 下单医院ID
     */
    private String hospitalId;
    
    /**
     * 患者ID
     */
    private String patientId;
    
    /**
     * 实验室名称
     */
    private String labName;
    
    /**
     * 实验室code码
     */
    private String labCode;
    
    /**
     * 关联服务单，多条用英文逗号分隔
     */
    private String associationServiceBillIds;
    
    /**
     * 主检测编码
     */
    private String limsTestCode;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 记录最后更新时间
     */
    private LocalDateTime updatedAt;
}
