package com.fmtsw.dto;

import lombok.Data;

/**
 * 订单导出DTO，包含19个字段（在快递单号后增加医院ID和送检科室）
 */
@Data
public class OrderExportDto {
    
    /**
     * 1. 序号（自动生成，从1开始递增）
     */
    private String sequenceNumber;
    
    /**
     * 2. 订单编号（使用serviceBillId）
     */
    private String orderNumber;
    
    /**
     * 3. 快递到达日期（使用sampleReceiveTime）
     */
    private String expressArrivalDate;
    
    /**
     * 4. 快递单号（手动填写，不导出）
     */
    private String expressTrackingNumber = "";
    
    /**
     * 5. 医院ID（使用hospitalId）
     */
    private String hospitalId;
    
    /**
     * 6. 送检科室（使用officeName）
     */
    private String submittingDepartment;
    
    /**
     * 7. 样本管编码（使用samplerCode）
     */
    private String sampleTubeCode;
    
    /**
     * 8. 采集时间（使用timeSampling）
     */
    private String collectionTime;
    
    /**
     * 9. 样本对应机构（使用labName）
     */
    private String sampleCorrespondingInstitution;
    
    /**
     * 10. 业务员（手动填写，不导出）
     */
    private String salesperson = "";
    
    /**
     * 11. 姓名（使用patientName）
     */
    private String patientName;
    
    /**
     * 12. 性别（使用sexText）
     */
    private String gender;
    
    /**
     * 13. 年龄（智能计算：如果已填写则导出，未填写则通过当前时间减去出生日期计算）
     */
    private String age;
    
    /**
     * 14. 身高（从临床信息json串中取出"身高(cm)"）
     */
    private String height;
    
    /**
     * 15. 体重（从临床信息json串中取出"体重(kg)"）
     */
    private String weight;
    
    /**
     * 16. 送检号码（手动填写，不导出）
     */
    private String submissionNumber = "";
    
    /**
     * 17. 检测项目（固定值：肠道微生态肠菌16s检测）
     */
    private String testItem = "肠道微生态肠菌16s检测";
    
    /**
     * 18. 疾病信息（从临床信息json串中取出"疾病信息"）
     */
    private String diseaseInformation;
    
    /**
     * 19. 出报告日期（使用reportTime）
     */
    private String reportDate;
    
    /**
     * 20. 是否出报告（手动填写，不导出）
     */
    private String whetherToGenerateReport = "";
}