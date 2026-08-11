package com.fmtsw.reportpush.mapper;

import com.fmtsw.reportpush.entity.ReportHospital;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 机构-医院编号映射 Mapper（db_report_bridge.report_hospital）
 */
@Mapper
public interface ReportHospitalMapper {

    /**
     * 全部映射（管理端列表）
     */
    List<ReportHospital> findAll();

    /**
     * 按机构名查询编号（上传时使用）
     */
    ReportHospital findByAgentName(@Param("agentName") String agentName);

    /**
     * 按机构名集合批量查询（订单列表回填 hospitalId）
     */
    List<ReportHospital> findByAgentNames(@Param("agentNames") List<String> agentNames);

    /**
     * 新增映射
     */
    int insert(ReportHospital hospital);

    /**
     * 更新映射（可改编号/备注）
     */
    int update(ReportHospital hospital);

    /**
     * 删除映射
     */
    int deleteById(@Param("id") Long id);
}
