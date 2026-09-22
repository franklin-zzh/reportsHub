package com.fmtsw.reportpush.ordermapper;

import com.fmtsw.reportpush.dto.OrderQuery;
import com.fmtsw.reportpush.dto.OrderRowDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单库（patient_database.samplelist）只读查询 Mapper
 * <p>
 * 走独立只读数据源（business.order-db），仅 SELECT，绝不写入。
 * </p>
 */
@Mapper
public interface OrderMapper {

    /**
     * 条件计数
     */
    long countOrders(OrderQuery query);

    /**
     * 条件分页查询订单
     */
    List<OrderRowDto> queryOrders(OrderQuery query);

    /**
     * 按采样编码查询单个订单
     */
    OrderRowDto findBySampleCode(@Param("sampleCode") String sampleCode);

    /**
     * 按样本管编码查询单个订单
     */
    OrderRowDto findByTubeId(@Param("tubeId") String tubeId);

    /**
     * 去重机构列表（筛选下拉）
     */
    List<String> listAgents();

    /**
     * 去重销售列表（可按机构过滤）
     */
    List<String> listSellers(@Param("agentName") String agentName);
}
