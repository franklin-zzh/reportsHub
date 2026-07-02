package com.fmtsw.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 医院下单推送响应
 * <p>
 * 遵循先声返回值格式：{ "code": 200, "message": "下单成功", "data": null }
 * </p>
 */
@Data
@AllArgsConstructor
public class HospitalOrderPushResponse {
    private int code;
    private String message;
    private Object data;

    public static HospitalOrderPushResponse success() {
        return new HospitalOrderPushResponse(200, "下单成功", null);
    }

    public static HospitalOrderPushResponse success(String message) {
        return new HospitalOrderPushResponse(200, message, null);
    }

    public static HospitalOrderPushResponse error(int code, String message) {
        return new HospitalOrderPushResponse(code, message, null);
    }
}
