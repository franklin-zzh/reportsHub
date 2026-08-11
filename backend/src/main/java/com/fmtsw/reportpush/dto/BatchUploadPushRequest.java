package com.fmtsw.reportpush.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 批量上传并推送请求
 */
@Data
public class BatchUploadPushRequest {

    /** 采样编码列表（1~100 条） */
    @NotEmpty(message = "请至少选择一个订单")
    private List<String> sampleCodes;
}
