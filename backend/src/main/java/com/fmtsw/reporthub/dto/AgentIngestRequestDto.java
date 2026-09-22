package com.fmtsw.reporthub.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Edge Agent 批量上报报告模型
 */
@Data
public class AgentIngestRequestDto {

    private List<ReportItem> reports;

    @Data
    public static class ReportItem {
        /** 实验室送检单号 (sample_id) */
        @NotBlank(message = "sampleCode 不能为空")
        private String sampleCode;

        /** 样本管编码 (医院条码 tube_id) */
        private String tubeId;

        /** 患者姓名 */
        private String patientName;

        /** 机构名 (agent) */
        private String agentName;

        /** 检测项目 */
        private String testItem;

        /** 报告版本 (默认1) */
        private Integer version = 1;

        /** 对象键 */
        @NotBlank(message = "objectKey 不能为空")
        private String objectKey;

        /** 存储桶 */
        private String bucketName;

        /** 原始文件名 */
        private String fileName;

        /** 本地服务器物理完整路径 */
        private String filePath;

        /** 原始大小 */
        private Long rawSize;

        /** 最终大小 */
        private Long finalSize;

        /** 是否包含电子签章 */
        private Boolean isDigitallySigned;

        /** 压缩比 */
        private BigDecimal compressionRatio;

        /** SHA256 哈希 */
        private String sha256Hash;
    }
}
