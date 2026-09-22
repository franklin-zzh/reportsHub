package com.fmtsw.reporthub.mapper;

import com.fmtsw.reporthub.entity.HubReportFile;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HubReportFileMapper {

    HubReportFile selectById(@Param("id") Long id);

    List<HubReportFile> selectByReportId(@Param("reportId") String reportId);

    HubReportFile selectDerivedOrRawByReportId(@Param("reportId") String reportId);

    HubReportFile selectByObjectKey(@Param("objectKey") String objectKey);

    int insert(HubReportFile file);

    int update(HubReportFile file);

    int deleteByReportId(@Param("reportId") String reportId);
}
