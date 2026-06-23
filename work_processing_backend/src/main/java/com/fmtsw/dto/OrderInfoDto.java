package com.fmtsw.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class OrderInfoDto {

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
    private List<YoaiOrderDetailResponse.ServiceItemDto> serviceItemList;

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

    @JsonProperty("expFileds")
    private YoaiOrderDetailResponse.ExpFieldsDto expFileds;
    
    // 院内信息字段
    @JsonProperty("hospitalOrderId")
    private String hospitalOrderId;
    
    @JsonProperty("patientAge")
    private String patientAge;
    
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
    
    @JsonProperty("createdAt")
    private String createdAt;
    
    @JsonProperty("updatedAt") 
    private String updatedAt;
    
    @JsonProperty("submittedCount")
    private Integer submittedCount;

    @JsonProperty("totalSamples")
    private Integer totalSamples;
    
    @JsonProperty("reportTime")
    private String reportTime;
}
