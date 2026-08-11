package com.fmtsw.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 报告推送（ReportPush）业务配置
 * <p>
 * 读取本地订单 → 操作员确认服务器上的报告文件 → 上传 RustFS → 调用医院推送接口。
 * </p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "business.report-push")
public class ReportPushProperties {

    /**
     * 医院推送接口地址（POST，Query 参数：id_code/sampleCode/name/mobile/file_path）
     */
    private String hospitalPushUrl;

    /**
     * 我方身份识别码（如 beijingfumate）
     */
    private String idCode = "beijingfumate";

    /**
     * 报告文件根目录（后端所在服务器的本地路径，或 UNC 路径）
     * 目录结构约定：{base-path}/{销售}/{机构}/*.pdf
     */
    private String basePath = "D:/report-push";

    /**
     * 推送接口超时（秒）
     */
    private int pushTimeoutSeconds = 15;

    /**
     * 本地 Agent 同步接口鉴权 Token（请求头 X-Agent-Token；未配置则拒绝所有 Agent 请求）
     */
    private String agentToken;
}
