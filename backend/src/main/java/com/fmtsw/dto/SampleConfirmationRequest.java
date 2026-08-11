package com.fmtsw.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 样品确认收到请求DTO
 */
public class SampleConfirmationRequest {
    
    /**
     * 服务单ID
     */
    @JsonProperty("serviceBillId")
    @NotBlank(message = "服务单ID不能为空")
    private String serviceBillId;
    
    /**
     * 产品编码
     */
    @JsonProperty("goodsCode")
    @NotBlank(message = "产品编码不能为空")
    private String goodsCode;
    
    /**
     * 样本编码列表
     */
    @JsonProperty("sampleCodeList")
    @NotEmpty(message = "样本编码列表不能为空")
    private List<String> sampleCodeList;
    
    public SampleConfirmationRequest() {}
    
    public SampleConfirmationRequest(String serviceBillId, String goodsCode, List<String> sampleCodeList) {
        this.serviceBillId = serviceBillId;
        this.goodsCode = goodsCode;
        this.sampleCodeList = sampleCodeList;
    }
    
    public String getServiceBillId() {
        return serviceBillId;
    }
    
    public void setServiceBillId(String serviceBillId) {
        this.serviceBillId = serviceBillId;
    }
    
    public String getGoodsCode() {
        return goodsCode;
    }
    
    public void setGoodsCode(String goodsCode) {
        this.goodsCode = goodsCode;
    }
    
    public List<String> getSampleCodeList() {
        return sampleCodeList;
    }
    
    public void setSampleCodeList(List<String> sampleCodeList) {
        this.sampleCodeList = sampleCodeList;
    }
    
    @Override
    public String toString() {
        return "SampleConfirmationRequest{" +
                "serviceBillId='" + serviceBillId + '\'' +
                ", goodsCode='" + goodsCode + '\'' +
                ", sampleCodeList=" + sampleCodeList +
                '}';
    }
}
