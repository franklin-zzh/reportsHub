package com.fmtsw.reportpush.dto;

import lombok.Data;

import java.util.List;

/**
 * 订单行（来自 patient_database.samplelist）+ 推送记录状态 + 本地报告文件检测结果
 */
@Data
public class OrderRowDto {

    /** 采样编码（samplelist.sample_id，推送给医院的 sampleCode） */
    private String sampleCode;

    /** 姓名（samplelist.name） */
    private String patientName;

    /** 样本管编码（samplelist.tube_id，医院条码） */
    private String tubeId;

    /** 手机号（samplelist.contact_info，可能为空） */
    private String contactInfo;

    /** 机构名（samplelist.agent） */
    private String agentName;

    /** 医院编号（report_hospital.hospital_id，桶内目录分类） */
    private String hospitalId;

    /** 销售名（samplelist.seller） */
    private String sellerName;

    /** 到达日期（samplelist.arrive_date） */
    private String arriveDate;

    /** 报告输出目录（samplelist.outputdir） */
    private String outputDir;

    /** 是否已出报告（samplelist.report_or_not） */
    private String reportOrNot;

    /** PDF报告物理文件路径（samplelist.reportPath） */
    private String reportPath;

    // ==================== 推送记录（db_report_bridge.report_push_record） ====================

    /** 推送状态：0 未上传 1 已上传 2 推送成功 3 推送失败 */
    private Integer pushStatus;

    /** 已上传的文件名 */
    private String fileName;

    /** 公开下载 URL（RustFS 公开读） */
    private String fileUrl;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 推送时间 yyyy-MM-dd HH:mm:ss */
    private String pushTime;

    /** 失败原因 */
    private String failReason;

    /** 上传时间 yyyy-MM-dd HH:mm:ss */
    private String uploadedAt;

    // ==================== 本地文件检测（{base-path}/{销售}/{机构}/*.pdf） ====================

    /** 目录下检测到的 pdf 文件名列表 */
    private List<String> detectedFiles;

    /** 检测到的 pdf 文件数量 */
    private Integer detectedCount;

    // ==================== 索引智能匹配（扫描 {base-path} 全树 + 采样编码/姓名双重校验） ====================

    /** 索引是否已初始化（false 表示尚未扫描报告文件，需先点击「扫描/匹配报告文件」） */
    private Boolean indexReady;

    /** 匹配到的报告文件名（最优） */
    private String matchedFile;

    /** 匹配方式（如「编码段+姓名」「姓名」），未匹配时为空 */
    private String matchMethod;

    /** 匹配到的候选文件名列表（按得分降序） */
    private List<String> matchedFiles;
}
