package com.fmtsw.reportpush.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * Agent 批量上报请求
 */
@Data
public class AgentUploadRequest {

    /** 上报记录（1~2000 条，Agent 侧分批） */
    @Valid
    @NotEmpty(message = "上报记录不能为空")
    @Size(max = 2000, message = "单次上报最多 2000 条")
    private List<AgentUploadRecord> records;
}
