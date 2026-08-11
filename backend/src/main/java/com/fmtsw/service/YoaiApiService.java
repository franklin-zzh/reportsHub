package com.fmtsw.service;

import com.fmtsw.dto.YoaiOrderDetailResponse;


/**
 * 先声API服务
 * 负责调用先声的接口获取订单详情
 */

public interface YoaiApiService {

    YoaiOrderDetailResponse getOrderDetail(Long orderId, java.time.LocalDateTime messageTime);


}
