package com.fmtsw.mapper;

import com.fmtsw.entity.HospitalOrderThirdparty;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 院内信息表Mapper
 */
@Mapper
public interface HospitalOrderThirdpartyMapper {
    
    /**
     * 根据服务单ID查询院内信息
     */
    HospitalOrderThirdparty selectByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 根据服务单ID列表批量查询院内信息
     */
    List<HospitalOrderThirdparty> selectByServiceBillIds(@Param("serviceBillIds") List<Long> serviceBillIds);
    
    /**
     * 插入院内信息
     */
    int insertHospitalOrderThirdparty(HospitalOrderThirdparty hospitalOrderThirdparty);
    
    /**
     * 更新院内信息
     */
    int updateHospitalOrderThirdparty(HospitalOrderThirdparty hospitalOrderThirdparty);
    
    /**
     * 删除院内信息
     */
    int deleteByServiceBillId(@Param("serviceBillId") Long serviceBillId);

    /**
     * 根据医院侧订单号查询院内信息
     */
    HospitalOrderThirdparty selectByHospitalOrderId(@Param("hospitalOrderId") String hospitalOrderId);

    /**
     * 根据医院侧订单号查询关联的服务单ID列表
     */
    List<Long> selectServiceBillIdsByHospitalOrderId(@Param("hospitalOrderId") String hospitalOrderId);
}
