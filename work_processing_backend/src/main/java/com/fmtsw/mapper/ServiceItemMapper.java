package com.fmtsw.mapper;

import com.fmtsw.entity.ServiceItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 检测项目表Mapper
 */
@Mapper
public interface ServiceItemMapper {
    
    /**
     * 根据服务单ID查询检测项目列表
     */
    List<ServiceItem> selectByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 根据服务单ID列表批量查询检测项目
     */
    List<ServiceItem> selectByServiceBillIds(@Param("serviceBillIds") List<Long> serviceBillIds);
    
    /**
     * 插入检测项目
     */
    int insertServiceItem(ServiceItem serviceItem);
    
    /**
     * 批量插入检测项目
     */
    int insertBatchServiceItems(@Param("serviceItems") List<ServiceItem> serviceItems);
    
    /**
     * 删除服务单下的所有检测项目
     */
    int deleteByServiceBillId(@Param("serviceBillId") Long serviceBillId);
}
