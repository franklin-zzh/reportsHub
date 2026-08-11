package com.fmtsw.dto;

/**
 * 样品确认收到响应DTO - 统一格式 {code, msg, data}
 */
public class SampleConfirmationResponse {
    
    /**
     * 响应码：0表示成功，其他表示失败
     */
    private String code;
    
    /**
     * 响应消息
     */
    private String msg;
    
    /**
     * 响应数据
     */
    private Object data;
    
    public SampleConfirmationResponse() {}
    
    public SampleConfirmationResponse(String code, String msg, Object data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }
    
    /**
     * 创建成功响应
     */
    public static SampleConfirmationResponse success(Object data) {
        return new SampleConfirmationResponse("0", "成功", data);
    }
    
    /**
     * 创建成功响应（无数据）
     */
    public static SampleConfirmationResponse success() {
        return new SampleConfirmationResponse("0", "成功", null);
    }
    
    /**
     * 创建失败响应
     */
    public static SampleConfirmationResponse error(String msg) {
        return new SampleConfirmationResponse("500", msg, null);
    }
    
    public String getCode() {
        return code;
    }
    
    public void setCode(String code) {
        this.code = code;
    }
    
    public String getMsg() {
        return msg;
    }
    
    public void setMsg(String msg) {
        this.msg = msg;
    }
    
    public Object getData() {
        return data;
    }
    
    public void setData(Object data) {
        this.data = data;
    }
    
    @Override
    public String toString() {
        return "SampleConfirmationResponse{" +
                "code=" + code +
                ", msg='" + msg + '\'' +
                ", data=" + data +
                '}';
    }
}
