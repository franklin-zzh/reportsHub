package com.fmtsw.medreportsync.mapper;

import com.fmtsw.medreportsync.entity.MedHospitalConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 第三方医院配置 Mapper
 */
@Mapper
public interface MedHospitalConfigMapper {

    /**
     * 按 accessKey 查询启用状态的医院配置（鉴权用）
     */
    MedHospitalConfig findActiveByAccessKey(@Param("accessKey") String accessKey);

    /**
     * 按主键查询
     */
    MedHospitalConfig findById(@Param("id") Long id);

    /**
     * 按医院编号查询
     */
    MedHospitalConfig findByHospitalId(@Param("hospitalId") String hospitalId);

    /**
     * 查询全部医院（按创建时间倒序）
     */
    List<MedHospitalConfig> findAll();

    /**
     * 新增
     */
    int insert(MedHospitalConfig config);

    /**
     * 更新
     */
    int update(MedHospitalConfig config);

    /**
     * 删除
     */
    int deleteById(@Param("id") Long id);
}
