package com.fmtsw.reportpush.mapper;

import com.fmtsw.reportpush.entity.ReportFileIndex;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 报告文件索引 Mapper（db_report_bridge.report_file_index，主库）
 * <p>
 * 数据由本地报告服务器 Agent 上报；云端只读查询 + upsert。
 * </p>
 */
@Mapper
public interface ReportFileIndexMapper {

    /**
     * 按采样编码精确查询（Agent 已确认的绑定，最可信）
     */
    ReportFileIndex findBySampleCode(@Param("sampleCode") String sampleCode);

    /**
     * 按文件名精确查询（前端从候选列表选择文件后定位 Agent 上报记录）
     */
    ReportFileIndex findByFileName(@Param("fileName") String fileName);

    /**
     * 按（姓名, 机构）精确查询（同名患者限定机构，避免跨机构误匹配）
     */
    List<ReportFileIndex> findByPatientNameAndAgent(@Param("patientName") String patientName,
                                                    @Param("agentName") String agentName);

    /**
     * 是否存在任何记录（判断 Agent 是否已同步过数据）
     */
    long countAll();

    /**
     * 批量上报 upsert（object_key 唯一）
     */
    int upsert(ReportFileIndex record);

    /**
     * 按 object_key 删除（Agent 同步删除时用）
     */
    int deleteByObjectKey(@Param("objectKey") String objectKey);
}
