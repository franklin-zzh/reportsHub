package com.fmtsw.mapper;

import com.fmtsw.entity.ExpFields;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 扩展字段表Mapper
 */
@Mapper
public interface ExpFieldsMapper {
    
    /**
     * 根据服务单ID查询扩展字段
     */
    ExpFields selectByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 根据服务单ID列表批量查询扩展字段信息
     */
    List<ExpFields> selectByServiceBillIds(@Param("serviceBillIds") List<Long> serviceBillIds);
    
    /**
     * 插入扩展字段
     */
    int insertExpFields(ExpFields expFields);
    
    /**
     * 更新扩展字段
     */
    int updateExpFields(ExpFields expFields);
    
    /**
     * 删除扩展字段
     */
    int deleteByServiceBillId(@Param("serviceBillId") Long serviceBillId);
}
