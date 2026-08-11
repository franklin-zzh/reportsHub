package com.fmtsw.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * 先声订单详情API响应DTO
 */
@Data
public class YoaiOrderDetailResponse {
    
    /**
     * 版本号
     */
    @JsonProperty("v")
    private Integer version;
    
    /**
     * 错误码
     */
    @JsonProperty("errorCode")
    private Integer errorCode;
    
    /**
     * 错误信息
     */
    @JsonProperty("errorMsg")
    private String errorMsg;
    
    /**
     * 响应数据
     */
    @JsonProperty("data")
    private OrderDetailData data;
    
    @Data
    public static class OrderDetailData {
        
        @JsonProperty("serviceBillId")
        private Long serviceBillId;
        
        @JsonProperty("patientName")
        private String patientName;
        
        @JsonProperty("sex")
        private Integer sex;
        
        @JsonProperty("clinicalInfo")
        private String clinicalInfo;
        
        @JsonProperty("clinicalInfoData")
        private String clinicalInfoData;
        
        @JsonProperty("timeBirthday")
        private String timeBirthday;
        
        @JsonProperty("status")
        private Integer status;
        
        @JsonProperty("serviceItemList")
        private List<ServiceItemDto> serviceItemList;
        
        @JsonProperty("hospitalId")
        private String hospitalId;
        
        @JsonProperty("patientId")
        private String patientId;
        
        @JsonProperty("labName")
        private String labName;
        
        @JsonProperty("labCode")
        private String labCode;
        
        @JsonProperty("associationServiceBillIds")
        private String associationServiceBillIds;
        
        @JsonProperty("limsTestCode")
        private String limsTestCode;
        
        @JsonProperty("expFileds")
        private ExpFieldsDto expFileds;
    }
    
    @Data
    public static class ServiceItemDto {
        
        @JsonProperty("limsTestCode")
        private String limsTestCode;
        
        @JsonProperty("samplerInfoList")
        private List<SamplerInfoDto> samplerInfoList;
        
        @JsonProperty("sampleCount")
        private Integer sampleCount;

        @JsonProperty("submittedCount")
        private Integer submittedCount;
        
        @JsonProperty("status")
        private Integer status;
    }
    
    @Data
    public static class SamplerInfoDto {
        
        @JsonProperty("samplerCode")
        private String samplerCode;
        
        @JsonProperty("samplePurpose")
        private Boolean samplePurpose;
        
        @JsonProperty("stopBindSampleCode")
        private Integer stopBindSampleCode;
        
        @JsonProperty("samplingType")
        private Integer samplingType;
        
        @JsonProperty("histologicOrigin")
        private String histologicOrigin;
        
        @JsonProperty("timeSampling")
        private String timeSampling;
        
        @JsonProperty("sampleReceiveTime")
        private String sampleReceiveTime;
        
        @JsonProperty("sampleTypeName")
        private String sampleTypeName;
        
        @JsonProperty("identityCode")
        private String identityCode;
        
        @JsonProperty("identityDesc")
        private String identityDesc;
        
        @JsonProperty("identityName")
        private String identityName;
        
        @JsonProperty("confirmed")
        private Integer confirmed;
        
        @JsonProperty("submissionCount")
        private Integer submissionCount;
        
        @JsonProperty("reportTime")
        private String reportTime;
    }
    
    @Data
    public static class ExpFieldsDto {
        
        @JsonProperty("doctorName")
        private String doctorName;
        
        @JsonProperty("departmentName")
        private String departmentName;
        
        @JsonProperty("isGift")
        private Integer isGift;
        
        @JsonProperty("hospitalOrderThirdparty")
        private HospitalOrderThirdpartyDto hospitalOrderThirdparty;
    }
    
    @Data
    public static class HospitalOrderThirdpartyDto {
        
        @JsonProperty("hospitalOrderId")
        private String hospitalOrderId;
        
        @JsonProperty("patientSex")
        private Integer patientSex;
        
        @JsonProperty("patientAge")
        private Integer patientAge;
        
        @JsonProperty("patientArea")
        private String patientArea;
        
        @JsonProperty("orderType")
        private Integer orderType;
        
        @JsonProperty("hospitalNum")
        private String hospitalNum;
        
        @JsonProperty("cardCode")
        private String cardCode;
        
        @JsonProperty("officeName")
        private String officeName;
        
        @JsonProperty("doctor")
        private String doctor;
        
        @JsonProperty("bedNum")
        private String bedNum;
        
        @JsonProperty("sampleId")
        private String sampleId;
        
        @JsonProperty("sampleType")
        private String sampleType;
        
        @JsonProperty("sampleTime")
        private String sampleTime;
        
        @JsonProperty("receiveTime")
        private String receiveTime;
    }
}
