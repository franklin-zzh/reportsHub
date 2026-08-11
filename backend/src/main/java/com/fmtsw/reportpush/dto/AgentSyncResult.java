package com.fmtsw.reportpush.dto;

import lombok.Data;

import java.util.List;

/**
 * Agent 上报处理结果
 */
@Data
public class AgentSyncResult {

    /** 成功入库条数 */
    private int accepted;

    /** 失败条数 */
    private int failed;

    /** 失败明细（单条原因） */
    private List<String> errors;
}
