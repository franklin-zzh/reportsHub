package com.fmtsw.reportpush.dto;

import lombok.Data;

/**
 * 报告文件索引状态（扫描结果 / 当前状态）
 */
@Data
public class IndexStatusDto {

    /** 是否正在扫描 */
    private boolean scanning;

    /** 索引中的 PDF 文件数 */
    private Integer fileCount;

    /** 最近一次扫描时间 yyyy-MM-dd HH:mm:ss（从未扫描成功时为 null） */
    private String lastScanTime;

    /** 扫描根目录（business.report-push.base-path） */
    private String rootPath;

    /** 根目录是否存在（false 时扫描会失败，需检查服务器路径/UNC 权限） */
    private boolean rootExists;
}
