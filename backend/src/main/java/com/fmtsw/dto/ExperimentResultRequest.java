package com.fmtsw.dto;

import lombok.Data;

import java.util.List;

/**
 * 实验结果保存请求DTO
 */
@Data
public class ExperimentResultRequest {

    /**
     * 服务单ID
     */
    private String serviceBillId;

    /**
     * 产品编码
     */
    private String goodsCode;

    /**
     * 节点编码，根据产品编码确定
     */
    private String nodeCode;

    /**
     * 样本编码列表
     */
    private List<String> sampleCodeList;

    /**
     * 实验结果，json格式，每个节点对应不同的字段
     */
    private String experimentResult;

    /**
     * 实验结果是否需要base64转换，如果实验结果json文本是经过base64编码的，则传true
     */
    private Boolean needBase64Convert;

}
