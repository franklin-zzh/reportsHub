package com.fmtsw.reporthub.service;

import com.fmtsw.dto.PageResult;
import com.fmtsw.reporthub.dto.AgentIngestRequestDto;
import com.fmtsw.reporthub.dto.HospitalAckRequestDto;
import com.fmtsw.reporthub.dto.HospitalConfigDto;
import com.fmtsw.reporthub.dto.ReportHubQueryDto;
import com.fmtsw.reporthub.dto.ReportQueryRequestDto;
import com.fmtsw.reporthub.dto.ReportRowDto;
import com.fmtsw.reporthub.entity.HubDeliveryAttempt;
import com.fmtsw.reporthub.entity.HubHospitalConfig;

import java.util.List;
import java.util.Map;

/**
 * ReportHub 报告分发中台核心服务接口
 */
public interface ReportHubDispatchService {

    /**
     * Agent 批量上报与录入报告（触发自动关联与分发）
     */
    Map<String, Object> ingestReports(AgentIngestRequestDto request);

    /**
     * 执行单条目标投递（Webhook Push）
     */
    boolean dispatchTarget(Long targetId);

    /**
     * 为医院或前端生成安全的报告直读预览 URL
     */
    String generatePreviewUrl(String hospitalId, String barCode, String reportId);

    /**
     * 医院 LIS 主动拉取报告列表 (Pull 模式)
     */
    PageResult<ReportRowDto> queryReportsByHospital(String hospitalId, ReportQueryRequestDto query);

    /**
     * 接收医院 LIS 最终业务回执 (ACK)
     */
    boolean processHospitalAck(HospitalAckRequestDto ackDto);

    /**
     * 管理后台：多维分页查询报告分发展板
     */
    PageResult<ReportRowDto> queryReportRows(ReportHubQueryDto query);

    /**
     * 管理后台：手动单条/批量重新触发分发
     */
    boolean retryDispatch(Long targetId);

    /**
     * 管理后台：查看投递尝试全量流水
     */
    List<HubDeliveryAttempt> getDeliveryAttempts(Long targetId);

    /**
     * 批量重试投递
     */
    int batchRetryTargets(List<Long> targetIds);

    /**
     * 管理端：获取指定日期的每日对账统计总览
     */
    List<com.fmtsw.reporthub.dto.ReconciliationSummaryDto> getReconciliationSummary(String date, String hospitalId);

    /**
     * 管理端：获取指定日期对账明细
     */
    List<ReportRowDto> getReconciliationDetails(String date, String hospitalId, String deliveryStatus);

    /**
     * 管理端：一键重试指定日期指定医院的全部异常报告
     */
    int batchRetryReconciliation(String date, String hospitalId);

    /**
     * 医院开放端：获取每日对账报文
     */
    com.fmtsw.reporthub.dto.HospitalReconciliationResponseDto getHospitalReconciliation(String hospitalId, String date);

    /**
     * 医院档案与分发策略列表
     */
    List<HubHospitalConfig> listHospitalConfigs();

    /**
     * 保存/更新医院分发策略
     */
    void saveHospitalConfig(HospitalConfigDto dto);

    /**
     * 删除医院策略配置
     */
    void deleteHospitalConfig(Long id);

    /**
     * 根据样本管编码 (tubeId) 或 实验室送检单号 (sampleCode) 查询物理报告文件路径及元数据
     */
    Map<String, Object> queryReportPhysicalPath(String tubeId, String sampleCode);
}
