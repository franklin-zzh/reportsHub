package com.fmtsw.reporthub.mapper;

import com.fmtsw.reporthub.entity.HubDeliveryAttempt;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HubDeliveryAttemptMapper {

    int insert(HubDeliveryAttempt attempt);

    List<HubDeliveryAttempt> selectByTargetId(@Param("targetId") Long targetId);
}
