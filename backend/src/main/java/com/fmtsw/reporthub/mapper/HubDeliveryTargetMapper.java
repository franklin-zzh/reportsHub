package com.fmtsw.reporthub.mapper;

import com.fmtsw.reporthub.entity.HubDeliveryTarget;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface HubDeliveryTargetMapper {

    HubDeliveryTarget selectById(@Param("id") Long id);

    HubDeliveryTarget selectByReportAndHospital(@Param("reportId") String reportId, @Param("hospitalId") String hospitalId);

    List<HubDeliveryTarget> selectByReportId(@Param("reportId") String reportId);

    List<HubDeliveryTarget> selectByHospitalAndBarcode(@Param("hospitalId") String hospitalId, @Param("barCode") String barCode);

    List<HubDeliveryTarget> selectPendingRetries(@Param("now") LocalDateTime now, @Param("limit") Integer limit);

    int insert(HubDeliveryTarget target);

    int update(HubDeliveryTarget target);

    int incrementFetchedCount(@Param("id") Long id);

    List<com.fmtsw.reporthub.dto.ReconciliationSummaryDto> selectReconciliationSummary(
            @Param("date") String date,
            @Param("hospitalId") String hospitalId);

    List<com.fmtsw.reporthub.dto.ReportRowDto> selectReconciliationDetails(
            @Param("date") String date,
            @Param("hospitalId") String hospitalId,
            @Param("deliveryStatus") String deliveryStatus);

    List<HubDeliveryTarget> selectFailedTargetsForDate(
            @Param("date") String date,
            @Param("hospitalId") String hospitalId);
}
