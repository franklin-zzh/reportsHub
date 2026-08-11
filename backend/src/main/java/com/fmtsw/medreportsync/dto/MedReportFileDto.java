package com.fmtsw.medreportsync.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报告文件信息 DTO（查询返回）
 */
@Data
public class MedReportFileDto {

    /**
     * 记录主键
     */
    private Long id;

    /**
     * 医院编号
     */
    private String hospitalId;

    /**
     * 第三方服务单号/条码号
     */
    private String serviceBillId;

    /**
     * 原始文件名
     */
    private String fileName;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 报告时间
     */
    private LocalDateTime reportTime;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 带签名的下载 URL（限时有效）
     */
    private String downloadUrl;
}
