package com.fmtsw.mapper;

import com.fmtsw.entity.OrderAttachment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单附件Mapper
 */
@Mapper
public interface OrderAttachmentMapper {
    
    /**
     * 根据订单ID查询附件列表
     */
    List<OrderAttachment> selectByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 插入单个附件
     */
    int insertAttachment(OrderAttachment attachment);
    
    /**
     * 批量插入附件
     */
    int insertBatchAttachments(@Param("attachments") List<OrderAttachment> attachments);
    
    /**
     * 根据订单ID删除附件
     */
    int deleteByServiceBillId(@Param("serviceBillId") Long serviceBillId);
    
    /**
     * 根据附件ID删除附件
     */
    int deleteByAttachmentId(@Param("attachmentId") Long attachmentId);
    
    /**
     * 更新附件信息
     */
    int updateAttachment(OrderAttachment attachment);
}