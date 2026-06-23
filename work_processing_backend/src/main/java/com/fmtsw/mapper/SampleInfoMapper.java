package com.fmtsw.mapper;

import com.fmtsw.entity.SampleInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 样本信息表Mapper
 */
@Mapper
public interface SampleInfoMapper {
    
    /**
     * 根据检测项目ID查询样本信息列表
     */
    List<SampleInfo> selectByItemId(@Param("itemId") Long itemId);
    
    /**
     * 根据检测项目ID列表批量查询样本信息
     */
    List<SampleInfo> selectByItemIds(@Param("itemIds") List<Long> itemIds);
    
    /**
     * 插入样本信息
     */
    int insertSampleInfo(SampleInfo sampleInfo);
    
    /**
     * 批量插入样本信息
     */
    int insertBatchSampleInfos(@Param("sampleInfos") List<SampleInfo> sampleInfos);
    
    /**
     * 删除检测项目下的所有样本信息
     */
    int deleteByItemId(@Param("itemId") Long itemId);
    
    /**
     * 根据服务单ID删除所有相关样本信息
     */
    int deleteByServiceBillId(@Param("serviceBillId") Long serviceBillId);

    /**
     * 根据样本编码列表查询确认状态
     */
    List<SampleInfo> selectConfirmedStatusByCodes(@Param("sampleCodes") List<String> sampleCodes);

    /**
     * 更新样本确认状态
     */
    int updateConfirmedStatus(@Param("samplerCode") String samplerCode, @Param("confirmed") Integer confirmed);

    /**
     * 确认样本接收，同时更新确认状态和接收时间
     */
    int confirmSampleReceived(@Param("samplerCode") String samplerCode, @Param("confirmed") Integer confirmed);

    /**
     * 查询样本确认状态
     */
    Integer getConfirmedStatus(@Param("samplerCode") String samplerCode);

    /**
     * 根据服务单ID查询所有样本
     */
    List<SampleInfo> selectSamplesByServiceBillId(@Param("serviceBillId") Long serviceBillId);

    /**
     * 根据服务单ID查询仅实验类型的样本（samplePurpose=true）
     */
    List<SampleInfo> selectExperimentSamplesByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
   
    /**
     * 增加样本的提交次数（submission_count += 1）
     */
    int incrementSubmissionCount(@Param("samplerCode") String samplerCode);
}
