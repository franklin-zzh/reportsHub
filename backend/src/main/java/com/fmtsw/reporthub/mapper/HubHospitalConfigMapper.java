package com.fmtsw.reporthub.mapper;

import com.fmtsw.reporthub.entity.HubHospitalConfig;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HubHospitalConfigMapper {

    HubHospitalConfig selectById(@Param("id") Long id);

    HubHospitalConfig selectByHospitalId(@Param("hospitalId") String hospitalId);

    HubHospitalConfig selectByAgentName(@Param("agentName") String agentName);

    List<HubHospitalConfig> selectAll();

    int insert(HubHospitalConfig config);

    int update(HubHospitalConfig config);

    int deleteById(@Param("id") Long id);
}
