package com.fmtsw.mapper;

import com.fmtsw.dto.ExternalOrderQueryCriteria;
import com.fmtsw.entity.ServiceBill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单主表Mapper
 */
@Mapper
public interface ServiceBillMapper {
    
    /**
     * 根据ID查询订单
     */
    ServiceBill selectByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 查询所有订单
     */
    List<ServiceBill> selectAllServiceBills();
    
    /**
     * 根据服务单ID列表批量查询订单
     */
    List<ServiceBill> selectByServiceBillIds(@Param("serviceBillIds") List<Long> serviceBillIds);
    
    /**
     * 根据创建时间范围查询订单
     * @param startTime 开始时间（包含）
     * @param endTime 结束时间（不包含，即小于endTime）
     */
    List<ServiceBill> selectByCreatedTimeRange(@Param("startTime") java.time.LocalDateTime startTime, 
                                                @Param("endTime") java.time.LocalDateTime endTime);
    
    /**
     * 插入订单信息
     */
    int insertServiceBill(ServiceBill serviceBill);
    
    /**
     * 更新订单信息
     */
    int updateServiceBill(ServiceBill serviceBill);
    
    /**
     * 检查订单是否存在
     */
    boolean existsByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 根据患者姓名模糊查询订单
     */
    List<ServiceBill> selectByPatientName(@Param("patientName") String patientName);
    
    /**
     * 分页查询订单数量
     */
    long countServiceBills(@Param("serviceBillId") Long serviceBillId, @Param("patientName") String patientName);
    
    /**
     * 分页查询订单列表
     */
    List<ServiceBill> selectServiceBillsPage(@Param("serviceBillId") Long serviceBillId, 
                                            @Param("patientName") String patientName,
                                            @Param("offset") int offset, 
                                            @Param("size") int size);

    /**
     * 根据第三方标准查询条件统计订单数量
     */
    long countServiceBillsByCriteria(@Param("criteria") ExternalOrderQueryCriteria criteria);

    /**
     * 根据第三方标准查询条件分页查询订单列表
     */
    List<ServiceBill> selectServiceBillsPageByCriteria(@Param("criteria") ExternalOrderQueryCriteria criteria);
}
