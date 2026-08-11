package com.fmtsw.reportpush.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 确认上传报告请求
 */
@Data
public class ConfirmUploadRequest {

    /** 采样编码 */
    @NotBlank(message = "采样编码不能为空")
    private String sampleCode;

    /** 报告文件名（目录下仅一个 PDF 时可不传；多个时必须指定） */
    private String fileName;
}
