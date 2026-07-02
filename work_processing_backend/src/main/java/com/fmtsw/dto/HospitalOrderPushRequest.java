package com.fmtsw.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 医院下单推送请求（院方LIS系统 → 本系统）
 * <p>
 * 医院有了新病人后，LIS 系统主动把病人信息、条码号、标本等数据推送给本系统。
 * 对应流程：第一步，医院下单接口。
 * </p>
 */
@Data
public class HospitalOrderPushRequest {

    // ========== 订单基本信息 ==========

    /** 必填，订单号（院方） */
    @NotBlank(message = "orderCode（院方订单号）不能为空")
    private String orderCode;

    /** 必填，检测项目（院方） */
    @NotBlank(message = "lisProduct（检测项目）不能为空")
    private String lisProduct;

    /** 必填，下单时间（院方），yyyy-MM-dd HH:mm:ss */
    @NotBlank(message = "orderCreateTime（下单时间）不能为空")
    private String orderCreateTime;

    /** 订单备注（院方） */
    private String orderRemark;

    /** 送检科室 */
    private String department;

    /** 条码号 */
    private String barCode;

    /** 必填，送检医生 */
    @NotBlank(message = "doctor（送检医生）不能为空")
    private String doctor;

    /** 患者ID（院方） */
    private String patientId;

    /** 必填，患者姓名 */
    @NotBlank(message = "patientName（患者姓名）不能为空")
    private String patientName;

    /** 必填，患者性别，男、女 */
    @NotBlank(message = "patientGender（患者性别）不能为空")
    private String patientGender;

    /** 必填，患者年龄 */
    @NotNull(message = "patientAge（患者年龄）不能为空")
    private Integer patientAge;

    /** 患者出生年月，yyyy-MM-dd */
    private String patientBirthday;

    /** 患者身份证 */
    private String patientIdentity;

    /** 必填，订单类型，1-门诊，2-住院，3-体检，4-急诊 */
    @NotNull(message = "orderType（订单类型）不能为空")
    private Integer orderType;

    /** 必填，门诊/住院号 */
    @NotBlank(message = "clinicNo（门诊/住院号）不能为空")
    private String clinicNo;

    /** 病区 */
    private String ward;

    /** 床号 */
    private String bedNo;

    /** 病理号 */
    private String pathologyNo;

    /** 分子病理号 */
    private String molecularPathologyNo;

    /** 临床诊断 */
    private String clinicalDiagnosis;

    /** 临床扩展信息，json串 */
    private String clinicalExtend;

    /** 申请单号 */
    private String applicationNo;

    // ========== 样本列表 ==========

    /** 必填，样本列表 */
    @NotEmpty(message = "sampleList（样本列表）不能为空")
    @Valid
    private List<@NotNull SampleItem> sampleList;

    /**
     * 样本项
     */
    @Data
    public static class SampleItem {

        /** 必填，采样时间，yyyy-MM-dd HH:mm:ss */
        @NotBlank(message = "samplingTime（采样时间）不能为空")
        private String samplingTime;

        /** 必填，样本编号 */
        @NotBlank(message = "sampleCode（样本编号）不能为空")
        private String sampleCode;

        /** 必填，样本类型 */
        @NotBlank(message = "sampleType（样本类型）不能为空")
        private String sampleType;

        /** 取样来源 */
        private String sampleAcquireOrigin;

        /** 接收时间，yyyy-MM-dd HH:mm:ss */
        private String sampleReceiveTime;
    }
}
