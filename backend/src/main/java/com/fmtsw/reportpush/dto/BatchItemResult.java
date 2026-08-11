package com.fmtsw.reportpush.dto;

import lombok.Data;

/**
 * 批量上传推送的单条处理结果
 */
@Data
public class BatchItemResult {

    /** 采样编码 */
    private String sampleCode;

    /** 是否成功（上传 + 推送均无异常；推送失败但上传成功也视为处理完成） */
    private boolean success;

    /** 结果描述（失败原因 / 推送结果说明） */
    private String message;

    /** 最终推送状态：0 未上传 1 已上传 2 推送成功 3 推送失败 */
    private Integer pushStatus;
}
