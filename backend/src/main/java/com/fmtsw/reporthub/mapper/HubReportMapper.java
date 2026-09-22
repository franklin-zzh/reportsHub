package com.fmtsw.reporthub.mapper;

import com.fmtsw.reporthub.dto.ReportRowDto;
import com.fmtsw.reporthub.entity.HubReport;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HubReportMapper {

    HubReport selectById(@Param("id") Long id);

    HubReport selectByReportId(@Param("reportId") String reportId);

    HubReport selectLatestBySampleCode(@Param("sampleCode") String sampleCode);

    HubReport selectLatestByTubeId(@Param("tubeId") String tubeId);

    int insert(HubReport report);

    int update(HubReport report);

    int demoteOldVersions(@Param("sampleCode") String sampleCode, @Param("newVersion") Integer newVersion, @Param("newReportId") String newReportId);

    List<ReportRowDto> queryReportRows(
            @Param("agentName") String agentName,
            @Param("hospitalId") String hospitalId,
            @Param("deliveryStatus") String deliveryStatus,
            @Param("sampleCode") String sampleCode,
            @Param("tubeId") String tubeId,
            @Param("patientName") String patientName,
            @Param("allowedAgents") List<String> allowedAgents,
            @Param("offset") Integer offset,
            @Param("limit") Integer limit
    );

    long countReportRows(
            @Param("agentName") String agentName,
            @Param("hospitalId") String hospitalId,
            @Param("deliveryStatus") String deliveryStatus,
            @Param("sampleCode") String sampleCode,
            @Param("tubeId") String tubeId,
            @Param("patientName") String patientName,
            @Param("allowedAgents") List<String> allowedAgents
    );
}
