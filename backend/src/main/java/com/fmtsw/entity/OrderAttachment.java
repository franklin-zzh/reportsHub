package com.fmtsw.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 订单附件表，存储病历图片、出院小结等文件
 */
@Data
public class OrderAttachment {
    
    /**
     * 附件自增ID
     */
    private Long attachmentId;
    
    /**
     * 关联的服务单ID
     */
    private Long serviceBillId;
    
    /**
     * 附件类型：medical_image-病历图片, discharge_summary-出院小结
     */
    private String attachmentType;
    
    /**
     * 文件URL地址
     */
    private String fileUrl;
    
    /**
     * 文件名称
     */
    private String fileName;
    
    /**
     * 文件大小（字节）
     */
    private Long fileSize;
    
    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 附件类型常量
     */
    public static class AttachmentType {
        public static final String MEDICAL_IMAGE = "medical_image";
        public static final String DISCHARGE_SUMMARY = "discharge_summary";
    }
}
