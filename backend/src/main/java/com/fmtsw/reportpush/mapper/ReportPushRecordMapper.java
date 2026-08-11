package com.fmtsw.reportpush.mapper;

import com.fmtsw.reportpush.entity.ReportPushRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 报告推送记录 Mapper（db_report_bridge.report_push_record）
 */
@Mapper
public interface ReportPushRecordMapper {

    /**
     * 按采样编码查询
     */
    ReportPushRecord findBySampleCode(@Param("sampleCode") String sampleCode);

    /**
     * 批量查询（订单列表回填状态）
     */
    List<ReportPushRecord> findBySampleCodes(@Param("codes") List<String> codes);

    /**
     * 按状态查询采样编码（状态筛选用）
     */
    List<String> findSampleCodesByStatus(@Param("status") Integer status);

    /**
     * 查询所有已有记录的采样编码（未上传 = NOT IN 此集合）
     */
    List<String> findAllSampleCodes();

    /**
     * 插入或更新（sample_code 唯一）
     */
    int upsert(ReportPushRecord record);

    /**
     * 按采样编码删除
     */
    int deleteBySampleCode(@Param("sampleCode") String sampleCode);
}
