package com.fmtsw.reporthub.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 每日对账汇总 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationSummaryDto {

    /** 医院唯一编号 */
    private String hospitalId;

    /** 医院名称 */
    private String hospitalName;

    /** 绑定机构名称 */
    private String agentName;

    /** 对账日期 (yyyy-MM-dd) */
    private String reconciliationDate;

    /** 应发总数 */
    private Long totalCount;

    /** 医院 LIS 最终业务确认数 (ACKED) */
    private Long ackedCount;

    /** 网络已送达待确认数 (NOTIFIED) */
    private Long notifiedCount;

    /** 待分发/重试中数 (PENDING / RETRY_SCHEDULED / SENDING) */
    private Long pendingCount;

    /** 投递死信/异常失败数 (DEAD) */
    private Long deadCount;

    /** 累计被查阅/下载次数 */
    private Long totalFetchedCount;

    /** 交付成功率百分比 (acked + notified) / total */
    public Double getSuccessRate() {
        if (totalCount == null || totalCount == 0) {
            return 0.0;
        }
        long success = (ackedCount != null ? ackedCount : 0) + (notifiedCount != null ? notifiedCount : 0);
        return BigDecimal.valueOf((double) success * 100 / totalCount)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
