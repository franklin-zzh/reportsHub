package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 院内信息表，存储医院内部的相关信息
 */
@Data
public class HospitalOrderThirdparty {
    
    /**
     * 院内信息自增ID
     */
    private Long hospitalInfoId;
    
    /**
     * 关联的服务单ID
     */
    private Long serviceBillId;
    
    /**
     * 医院订单id
     */
    private String hospitalOrderId;
    
    /**
     * 患者性别：1-男，2-女
     */
    private Integer patientSex;
    
    /**
     * 患者年龄（岁）
     */
    private Integer patientAge;
    
    /**
     * 所属病区
     */
    private String patientArea;
    
    /**
     * 订单类型：1-门诊，2-住院，7-其他
     */
    private Integer orderType;
    
    /**
     * 住院号
     */
    private String hospitalNum;
    
    /**
     * 门诊号
     */
    private String cardCode;
    
    /**
     * 科室名称
     */
    private String officeName;
    
    /**
     * 申请医生姓名
     */
    private String doctor;
    
    /**
     * 患者床号
     */
    private String bedNum;
    
    /**
     * 条码号
     */
    private String sampleId;
    
    /**
     * 样本类型
     */
    private String sampleType;
    
    /**
     * 采样时间
     */
    private LocalDateTime sampleTime;
    
    /**
     * 接收时间
     */
    private LocalDateTime receiveTime;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
}
