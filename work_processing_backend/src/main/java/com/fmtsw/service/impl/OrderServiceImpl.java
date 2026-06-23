package com.fmtsw.service.impl;

import com.fmtsw.constant.NotificationType;
import com.fmtsw.dto.YoaiOrderDetailResponse;
import com.fmtsw.entity.*;
import com.fmtsw.mapper.*;
import com.fmtsw.service.OrderInfoService;
import com.fmtsw.service.OrderService;
import com.fmtsw.service.WebSocketNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {
    
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    ServiceBillMapper serviceBillMapper;

    @Autowired
    ServiceItemMapper serviceItemMapper;
    @Autowired
    SampleInfoMapper sampleInfoMapper;
    @Autowired
    HospitalOrderThirdpartyMapper hospitalOrderThirdpartyMapper;
    @Autowired
    ExpFieldsMapper expFieldsMapper;
    @Autowired
    OrderAttachmentMapper orderAttachmentMapper;
    @Autowired
    WebSocketNotificationService webSocketNotificationService;
    @Autowired
    OrderInfoService orderInfoService;
    @Autowired
    ObjectMapper objectMapper;

    public OrderServiceImpl(ServiceBillMapper serviceBillMapper,
                        ServiceItemMapper serviceItemMapper,
                        SampleInfoMapper sampleInfoMapper,
                        HospitalOrderThirdpartyMapper hospitalOrderThirdpartyMapper,
                        ExpFieldsMapper expFieldsMapper,
                        OrderAttachmentMapper orderAttachmentMapper,
                        WebSocketNotificationService webSocketNotificationService,
                        OrderInfoService orderInfoService) {
        this.serviceBillMapper = serviceBillMapper;
        this.serviceItemMapper = serviceItemMapper;
        this.sampleInfoMapper = sampleInfoMapper;
        this.hospitalOrderThirdpartyMapper = hospitalOrderThirdpartyMapper;
        this.expFieldsMapper = expFieldsMapper;
        this.orderAttachmentMapper = orderAttachmentMapper;
        this.webSocketNotificationService = webSocketNotificationService;
        this.orderInfoService = orderInfoService;
    }

    /**
     * 保存或更新订单详情
     *
     * @param orderDetail 订单详情
     * @param notificationType 通知类型：1-新增，2-修改
     */
    @Transactional
    @Override
    public void saveOrUpdateOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail, Integer notificationType) {
        String typeDesc = NotificationType.getTypeDescription(notificationType);
        log.info("保存订单详情: serviceBillId={}, notificationType={} ({})",
                orderDetail.getServiceBillId(), notificationType, typeDesc);

        try {
            // 检查订单是否存在
            boolean exists = serviceBillMapper.existsByServiceBillId(orderDetail.getServiceBillId());

            // 根据通知类型进行不同的处理逻辑
            if (NotificationType.ADD.equals(notificationType)) {
                // 新增通知
                if (exists) {
                    log.warn("新增通知但订单已存在，跳过处理: serviceBillId={}", orderDetail.getServiceBillId());
                    return;
                } else {
                    insertOrderDetail(orderDetail);
                }
            } else if (NotificationType.UPDATE.equals(notificationType)) {
                // 修改通知
                if (exists) {
                    updateOrderDetail(orderDetail);
                } else {
                    log.warn("修改通知但订单不存在，将执行插入操作: serviceBillId={}", orderDetail.getServiceBillId());
                    insertOrderDetail(orderDetail);
                }
            } else {
                // 兼容旧的调用方式，按存在性决定操作
                if (exists) {
                    updateOrderDetail(orderDetail);
                } else {
                    insertOrderDetail(orderDetail);
                }
            }

            log.info("订单详情保存成功: serviceBillId={}, notificationType={} ({})",
                    orderDetail.getServiceBillId(), notificationType, typeDesc);

            // 发送WebSocket通知给前端
            if (notificationType != null) {
                webSocketNotificationService.sendOrderNotification(orderDetail.getServiceBillId(), notificationType);
            }

            // 清除相关缓存
            try {
                orderInfoService.evictOrderCachesAfterUpdate(orderDetail.getServiceBillId());
                log.info("缓存清除成功: serviceBillId={}", orderDetail.getServiceBillId());
            } catch (Exception e) {
                log.warn("缓存清除失败: serviceBillId={}", orderDetail.getServiceBillId(), e);
            }

        } catch (Exception e) {
            log.error("保存订单详情失败: serviceBillId={}, notificationType={}",
                    orderDetail.getServiceBillId(), notificationType, e);
            throw new RuntimeException("保存订单详情失败", e);
        }
    }

    /**
     * 保存或更新订单详情（兼容旧接口）
     *
     * @param orderDetail 订单详情
     */
    @Transactional
    @Override
    public void saveOrUpdateOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail) {
        saveOrUpdateOrderDetail(orderDetail, null);
    }

    /**
     * 插入新订单详情
     */
    private void insertOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail) {
        LocalDateTime now = LocalDateTime.now();

        // 1. 插入服务单主表
        ServiceBill serviceBill = convertToServiceBill(orderDetail);
        serviceBill.setCreatedAt(now);
        serviceBill.setUpdatedAt(now);
        serviceBillMapper.insertServiceBill(serviceBill);

        // 2. 插入扩展字段表
        if (orderDetail.getExpFileds() != null) {
            ExpFields expFields = convertToExpFields(orderDetail.getExpFileds(), orderDetail.getServiceBillId());
            expFields.setCreatedAt(now);
            expFieldsMapper.insertExpFields(expFields);
            
            // 插入医院订单第三方信息
            if (orderDetail.getExpFileds().getHospitalOrderThirdparty() != null) {
                HospitalOrderThirdparty hospitalInfo = convertToHospitalOrderThirdparty(
                        orderDetail.getExpFileds().getHospitalOrderThirdparty(), 
                        orderDetail.getServiceBillId());
                hospitalInfo.setCreatedAt(now);
                hospitalOrderThirdpartyMapper.insertHospitalOrderThirdparty(hospitalInfo);
            }
        }

        // 3. 插入检测项目和样本信息
        if (orderDetail.getServiceItemList() != null && !orderDetail.getServiceItemList().isEmpty()) {
            insertServiceItemsAndSamples(orderDetail.getServiceItemList(), orderDetail.getServiceBillId(), now, null);
        }
        
        // 4. 处理附件信息（病历图片、出院小结等）
        insertAttachments(orderDetail, now);
    }

    /**
     * 更新现有订单详情
     */
    private void updateOrderDetail(YoaiOrderDetailResponse.OrderDetailData orderDetail) {
        LocalDateTime now = LocalDateTime.now();

        // 1. 更新服务单主表
        ServiceBill serviceBill = convertToServiceBill(orderDetail);
        serviceBill.setUpdatedAt(now);
        serviceBillMapper.updateServiceBill(serviceBill);

        // 2. 在删除样本信息之前，先保存现有的confirmed和sample_receive_time字段
        Map<String, SampleFieldsBackup> sampleFieldsBackupMap = new HashMap<>();
        List<SampleInfo> existingSamples = sampleInfoMapper.selectSamplesByServiceBillId(orderDetail.getServiceBillId());
        for (SampleInfo sample : existingSamples) {
            sampleFieldsBackupMap.put(sample.getSamplerCode(), 
                new SampleFieldsBackup(sample.getConfirmed(), sample.getSampleReceiveTime()));
        }

        // 3. 删除并重新插入关联数据（按依赖关系顺序删除）
        // 先删除孙表：样本信息表（依赖检测项目）
        sampleInfoMapper.deleteByServiceBillId(orderDetail.getServiceBillId());
        // 再删除子表：检测项目表、扩展字段表、院内信息表、附件表
        serviceItemMapper.deleteByServiceBillId(orderDetail.getServiceBillId());
        expFieldsMapper.deleteByServiceBillId(orderDetail.getServiceBillId());
        hospitalOrderThirdpartyMapper.deleteByServiceBillId(orderDetail.getServiceBillId());
        orderAttachmentMapper.deleteByServiceBillId(orderDetail.getServiceBillId());

        // 3. 插入扩展字段表
        if (orderDetail.getExpFileds() != null) {
            ExpFields expFields = convertToExpFields(orderDetail.getExpFileds(), orderDetail.getServiceBillId());
            expFields.setCreatedAt(now);
            expFieldsMapper.insertExpFields(expFields);
            
            // 插入医院订单第三方信息
            if (orderDetail.getExpFileds().getHospitalOrderThirdparty() != null) {
                HospitalOrderThirdparty hospitalInfo = convertToHospitalOrderThirdparty(
                        orderDetail.getExpFileds().getHospitalOrderThirdparty(), 
                        orderDetail.getServiceBillId());
                hospitalInfo.setCreatedAt(now);
                hospitalOrderThirdpartyMapper.insertHospitalOrderThirdparty(hospitalInfo);
            }
        }

        // 4. 插入检测项目和样本信息（传递字段备份以保护confirmed和sample_receive_time）
        if (orderDetail.getServiceItemList() != null && !orderDetail.getServiceItemList().isEmpty()) {
            insertServiceItemsAndSamples(orderDetail.getServiceItemList(), orderDetail.getServiceBillId(), now, sampleFieldsBackupMap);
        }
        
        // 5. 处理附件信息（病历图片、出院小结等）
        insertAttachments(orderDetail, now);
    }

    /**
     * 插入检测项目和样本信息
     */
    private void insertServiceItemsAndSamples(List<YoaiOrderDetailResponse.ServiceItemDto> serviceItemList,
                                              Long serviceBillId, LocalDateTime now, 
                                              Map<String, SampleFieldsBackup> sampleFieldsBackupMap) {
        log.info("开始处理检测项目和样本信息: serviceBillId={}, 检测项目数量={}", serviceBillId, serviceItemList.size());
        List<ServiceItem> serviceItems = new ArrayList<>();

        // 数据校验：检查必填字段
        for (int i = 0; i < serviceItemList.size(); i++) {
            YoaiOrderDetailResponse.ServiceItemDto itemDto = serviceItemList.get(i);
            
            // 校验lims_test_code不能为空
            if (itemDto.getLimsTestCode() == null || itemDto.getLimsTestCode().trim().isEmpty()) {
                log.error("检测项目数据校验失败: serviceBillId={}, 第{}个检测项目的lims_test_code为空, 完整数据: {}", 
                    serviceBillId, i + 1, itemDto);
                throw new IllegalArgumentException(String.format(
                    "检测项目数据不完整：第%d个检测项目的lims_test_code不能为空 (serviceBillId: %d)", 
                    i + 1, serviceBillId));
            }
        }

        for (YoaiOrderDetailResponse.ServiceItemDto itemDto : serviceItemList) {
            ServiceItem serviceItem = new ServiceItem();
            serviceItem.setServiceBillId(serviceBillId);
            serviceItem.setLimsTestCode(itemDto.getLimsTestCode());
            serviceItem.setCreatedAt(now);
            serviceItems.add(serviceItem);
        }

        // 批量插入检测项目
        if (!serviceItems.isEmpty()) {
            serviceItemMapper.insertBatchServiceItems(serviceItems);

            // 插入样本信息
            for (int i = 0; i < serviceItems.size(); i++) {
                ServiceItem serviceItem = serviceItems.get(i);
                YoaiOrderDetailResponse.ServiceItemDto itemDto = serviceItemList.get(i);

                if (itemDto.getSamplerInfoList() != null && !itemDto.getSamplerInfoList().isEmpty()) {
                    List<SampleInfo> sampleInfos = new ArrayList<>();

                    for (YoaiOrderDetailResponse.SamplerInfoDto samplerDto : itemDto.getSamplerInfoList()) {
                        SampleInfo sampleInfo = convertToSampleInfo(samplerDto, serviceItem.getItemId(), sampleFieldsBackupMap);
                        sampleInfo.setCreatedAt(now);
                        sampleInfos.add(sampleInfo);
                    }

                    sampleInfoMapper.insertBatchSampleInfos(sampleInfos);
                }
            }
        }
        
        log.info("检测项目和样本信息处理完成: serviceBillId={}, 插入检测项目{}个", serviceBillId, serviceItems.size());
    }

    /**
     * 转换为ServiceBill实体
     */
    private ServiceBill convertToServiceBill(YoaiOrderDetailResponse.OrderDetailData orderDetail) {
        ServiceBill serviceBill = new ServiceBill();
        serviceBill.setServiceBillId(orderDetail.getServiceBillId());
        serviceBill.setPatientName(orderDetail.getPatientName());
        serviceBill.setSex(orderDetail.getSex());
        serviceBill.setClinicalInfo(orderDetail.getClinicalInfo());
        serviceBill.setClinicalInfoData(orderDetail.getClinicalInfoData());
        serviceBill.setTimeBirthday(parseDateTime(orderDetail.getTimeBirthday()));
        serviceBill.setStatus(orderDetail.getStatus());
        serviceBill.setHospitalId(orderDetail.getHospitalId());
        serviceBill.setPatientId(orderDetail.getPatientId());
        serviceBill.setLabName(orderDetail.getLabName());
        serviceBill.setLabCode(orderDetail.getLabCode());
        serviceBill.setAssociationServiceBillIds(orderDetail.getAssociationServiceBillIds());
        serviceBill.setLimsTestCode(orderDetail.getLimsTestCode());
        return serviceBill;
    }

    /**
     * 转换为ExpFields实体
     */
    private ExpFields convertToExpFields(YoaiOrderDetailResponse.ExpFieldsDto expFieldsDto, Long serviceBillId) {
        ExpFields expFields = new ExpFields();
        expFields.setServiceBillId(serviceBillId);
        expFields.setDoctorName(expFieldsDto.getDoctorName());
        expFields.setDepartmentName(expFieldsDto.getDepartmentName());
        expFields.setIsGift(expFieldsDto.getIsGift());
        return expFields;
    }

    /**
     * 转换为SampleInfo实体
     */
    private SampleInfo convertToSampleInfo(YoaiOrderDetailResponse.SamplerInfoDto samplerDto, Long itemId, 
                                         Map<String, SampleFieldsBackup> sampleFieldsBackupMap) {
        SampleInfo sampleInfo = new SampleInfo();
        sampleInfo.setItemId(itemId);
        sampleInfo.setSamplerCode(samplerDto.getSamplerCode());
        sampleInfo.setSamplePurpose(samplerDto.getSamplePurpose());
        sampleInfo.setStopBindSampleCode(samplerDto.getStopBindSampleCode());
        sampleInfo.setSamplingType(samplerDto.getSamplingType());
        sampleInfo.setHistologicOrigin(samplerDto.getHistologicOrigin());
        sampleInfo.setTimeSampling(parseDateTime(samplerDto.getTimeSampling()));
        sampleInfo.setSampleTypeName(samplerDto.getSampleTypeName());
        sampleInfo.setIdentityCode(samplerDto.getIdentityCode());
        sampleInfo.setIdentityDesc(samplerDto.getIdentityDesc());
        sampleInfo.setIdentityName(samplerDto.getIdentityName());
        
        // 保护confirmed和sample_receive_time字段：优先使用备份值，如果没有备份则使用DTO值
        if (sampleFieldsBackupMap != null && sampleFieldsBackupMap.containsKey(samplerDto.getSamplerCode())) {
            SampleFieldsBackup backup = sampleFieldsBackupMap.get(samplerDto.getSamplerCode());
            sampleInfo.setConfirmed(backup.getConfirmed());
            sampleInfo.setSampleReceiveTime(backup.getSampleReceiveTime());
            log.debug("使用备份字段值: samplerCode={}, confirmed={}, sampleReceiveTime={}", 
                samplerDto.getSamplerCode(), backup.getConfirmed(), backup.getSampleReceiveTime());
        } else {
            // 如果没有备份数据（新增订单），使用DTO中的值
            sampleInfo.setSampleReceiveTime(parseDateTime(samplerDto.getSampleReceiveTime()));
            sampleInfo.setConfirmed(samplerDto.getConfirmed() != null ? samplerDto.getConfirmed() : 0);
        }
        
        return sampleInfo;
    }

    /**
     * 转换为HospitalOrderThirdparty实体
     */
    private HospitalOrderThirdparty convertToHospitalOrderThirdparty(
            YoaiOrderDetailResponse.HospitalOrderThirdpartyDto dto, Long serviceBillId) {
        HospitalOrderThirdparty entity = new HospitalOrderThirdparty();
        entity.setServiceBillId(serviceBillId);
        entity.setHospitalOrderId(dto.getHospitalOrderId());
        entity.setPatientSex(dto.getPatientSex());
        entity.setPatientAge(dto.getPatientAge());
        entity.setPatientArea(dto.getPatientArea());
        entity.setOrderType(dto.getOrderType());
        entity.setHospitalNum(dto.getHospitalNum());
        entity.setCardCode(dto.getCardCode());
        entity.setOfficeName(dto.getOfficeName());
        entity.setDoctor(dto.getDoctor());
        entity.setBedNum(dto.getBedNum());
        entity.setSampleId(dto.getSampleId());
        entity.setSampleType(dto.getSampleType());
        entity.setSampleTime(parseDateTime(dto.getSampleTime()));
        entity.setReceiveTime(parseDateTime(dto.getReceiveTime()));
        return entity;
    }

    /**
     * 处理附件信息
     */
    private void insertAttachments(YoaiOrderDetailResponse.OrderDetailData orderDetail, LocalDateTime now) {
        List<OrderAttachment> attachments = new ArrayList<>();
        
        // 解析clinicalInfoData中的附件信息
        if (orderDetail.getClinicalInfoData() != null) {
            // 这里需要解析JSON格式的临床信息数据
            // 根据实际JSON结构提取病历图片和出院小结
            // 示例实现：
            extractAttachmentsFromClinicalData(orderDetail.getClinicalInfoData(), 
                    orderDetail.getServiceBillId(), attachments, now);
        }
        
        // 批量插入附件
        if (!attachments.isEmpty()) {
            orderAttachmentMapper.insertBatchAttachments(attachments);
        }
    }

    /**
     * 从临床信息数据中提取附件信息
     */
    private void extractAttachmentsFromClinicalData(String clinicalInfoData, 
            Long serviceBillId, List<OrderAttachment> attachments, LocalDateTime now) {
        try {
            if (clinicalInfoData == null || clinicalInfoData.trim().isEmpty()) {
                return;
            }
            
            JsonNode rootNode = objectMapper.readTree(clinicalInfoData);
            
            // 提取病历图片
            if (rootNode.has("上传病历图片")) {
                JsonNode medicalImages = rootNode.get("上传病历图片");
                extractImageUrls(medicalImages, serviceBillId, 
                        OrderAttachment.AttachmentType.MEDICAL_IMAGE, attachments, now);
            }
            
            // 提取出院小结
            if (rootNode.has("出院小结")) {
                JsonNode dischargeSummaries = rootNode.get("出院小结");
                extractImageUrls(dischargeSummaries, serviceBillId,
                        OrderAttachment.AttachmentType.DISCHARGE_SUMMARY, attachments, now);
            }
            
            log.info("成功解析临床信息数据中的附件: serviceBillId={}, 附件数量={}", serviceBillId, attachments.size());
            
        } catch (Exception e) {
            log.warn("解析临床信息数据中的附件失败: serviceBillId={}", serviceBillId, e);
        }
    }

    /**
     * 提取图片URL并创建附件实体
     */
    private void extractImageUrls(JsonNode imageArrayNode, Long serviceBillId, 
            String attachmentType, List<OrderAttachment> attachments, LocalDateTime now) {
        if (imageArrayNode == null || !imageArrayNode.isArray()) {
            return;
        }
        
        for (JsonNode imageNode : imageArrayNode) {
            if (imageNode.isTextual()) {
                String imageUrl = imageNode.asText();
                if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                    OrderAttachment attachment = createAttachmentFromUrl(
                            imageUrl, serviceBillId, attachmentType, now);
                    if (attachment != null) {
                        attachments.add(attachment);
                        log.debug("添加附件: type={}, url={}, serviceBillId={}", 
                                attachmentType, imageUrl, serviceBillId);
                    }
                }
            }
        }
    }
    
    /**
     * 根据URL创建附件实体
     */
    private OrderAttachment createAttachmentFromUrl(String fileUrl, Long serviceBillId, 
            String attachmentType, LocalDateTime now) {
        try {
            OrderAttachment attachment = new OrderAttachment();
            attachment.setServiceBillId(serviceBillId);
            attachment.setAttachmentType(attachmentType);
            attachment.setFileUrl(fileUrl);
            attachment.setCreatedAt(now);
            
            // 从URL中提取文件名
            String fileName = extractFileNameFromUrl(fileUrl);
            attachment.setFileName(fileName);
            
            // 这里无法直接获取文件大小，可以设为null或者在后续异步获取
            attachment.setFileSize(null);
            
            return attachment;
        } catch (Exception e) {
            log.warn("创建附件实体失败: url={}, serviceBillId={}", fileUrl, serviceBillId, e);
            return null;
        }
    }
    
    /**
     * 从URL中提取文件名
     */
    private String extractFileNameFromUrl(String fileUrl) {
        if (fileUrl == null || fileUrl.trim().isEmpty()) {
            return "unknown";
        }
        
        try {
            // 获取URL路径的最后一部分作为文件名
            String[] parts = fileUrl.split("/");
            if (parts.length > 0) {
                String fileName = parts[parts.length - 1];
                // 如果文件名包含查询参数，去掉它们
                if (fileName.contains("?")) {
                    fileName = fileName.substring(0, fileName.indexOf("?"));
                }
                return fileName.isEmpty() ? "unknown" : fileName;
            }
        } catch (Exception e) {
            log.warn("提取文件名失败: url={}", fileUrl, e);
        }
        
        return "unknown";
    }
    
    /**
     * 将字符串时间转换为LocalDateTime
     */
    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeStr, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            log.warn("Failed to parse date time: {}", dateTimeStr, e);
            return null;
        }
    }
    
    /**
     * 将LocalDateTime转换为字符串
     */
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DATE_TIME_FORMATTER);
    }
    
    /**
     * 样本字段备份内部类，用于在更新订单时保护confirmed和sample_receive_time字段
     */
    private static class SampleFieldsBackup {
        private final Integer confirmed;
        private final LocalDateTime sampleReceiveTime;
        
        public SampleFieldsBackup(Integer confirmed, LocalDateTime sampleReceiveTime) {
            this.confirmed = confirmed;
            this.sampleReceiveTime = sampleReceiveTime;
        }
        
        public Integer getConfirmed() { return confirmed; }
        public LocalDateTime getSampleReceiveTime() { return sampleReceiveTime; }
    }
}
