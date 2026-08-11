package com.fmtsw.medreportsync.mapper;

import com.fmtsw.medreportsync.entity.MedReportFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 报告文件记录 Mapper
 */
@Mapper
public interface MedReportFileMapper {

    /**
     * 新增记录
     */
    int insert(MedReportFile record);

    /**
     * 按主键查询
     */
    MedReportFile findById(@Param("id") Long id);

    /**
     * 按医院 + 服务单号查询（一个医院一个 serviceBillId 仅一份报告）
     */
    MedReportFile findByHospitalAndBill(@Param("hospitalId") String hospitalId,
                                        @Param("serviceBillId") String serviceBillId);

    /**
     * 条件分页查询（hospitalId 必填；serviceBillId / 时间范围可选）
     */
    List<MedReportFile> query(@Param("hospitalId") String hospitalId,
                              @Param("serviceBillId") String serviceBillId,
                              @Param("startTime") String startTime,
                              @Param("endTime") String endTime,
                              @Param("offset") int offset,
                              @Param("size") int size);

    /**
     * 条件计数
     */
    long count(@Param("hospitalId") String hospitalId,
               @Param("serviceBillId") String serviceBillId,
               @Param("startTime") String startTime,
               @Param("endTime") String endTime);

    /**
     * 更新记录（更新/替换文件时）
     */
    int update(MedReportFile record);

    /**
     * 按主键删除
     */
    int deleteById(@Param("id") Long id);
}
