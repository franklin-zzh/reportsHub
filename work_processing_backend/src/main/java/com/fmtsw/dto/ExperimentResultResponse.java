package com.fmtsw.dto;

import lombok.Data;

/**
 * 实验结果保存响应DTO
 */
@Data
public class ExperimentResultResponse {

    /**
     * 响应码
     */
    private String code;

    /**
     * 响应消息
     */
    private String message;

    /**
     * 响应数据
     */
    private Object data;

    /**
     * 是否成功
     */
    private Boolean success;
}
