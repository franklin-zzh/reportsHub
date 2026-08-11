package com.fmtsw.service;


import com.fmtsw.dto.YoaiOrderDetailResponse;


/**
 * 订单服务
 * 负责订单数据的保存和更新
 */

public interface OrderService {

    void saveOrUpdateOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail, Integer notificationType);
    void saveOrUpdateOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail);

}
