package com.fmtsw.controller;


import com.fmtsw.dto.ExperimentResultRequest;
import com.fmtsw.entity.SampleInfo;
import com.fmtsw.entity.ServiceBill;
import com.fmtsw.mapper.SampleInfoMapper;
import com.fmtsw.mapper.ServiceBillMapper;
import com.fmtsw.service.ExperimentResultService;
import com.fmtsw.service.AliyunOssFileService;
import com.fmtsw.service.UnifiedCacheService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * 实验结果控制器
 * 提供保存实验结果的REST接口
 */
@RestController
@RequestMapping("/api/experiment")
@Slf4j
public class ExperimentResultController {

    @Autowired
    private ExperimentResultService experimentResultService;

    @Autowired
    private SampleInfoMapper sampleInfoMapper;

    @Autowired
    private ServiceBillMapper serviceBillMapper;

    @Autowired
    private UnifiedCacheService unifiedCacheService;

    @Autowired
    private AliyunOssFileService fileStorageService;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 保存实验结果接口
     * 第三方API调用：直接返回LIMS原生响应，不做任何二次封装
     *
     * @param request 实验结果请求
     * @return LIMS原生响应
     */
    @PreAuthorize("hasAuthority('experiment:save')")
    @PostMapping("/saveResult")
    public ResponseEntity<Object> saveExperimentResult(@RequestBody ExperimentResultRequest request) {
        log.info("接收保存实验结果请求: {}", request);

        // 参数校验 - 使用统一的{code, msg, data}格式
        if (request.getServiceBillId() == null || request.getServiceBillId().trim().isEmpty()) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("code", 500);
            errorResponse.put("msg", "服务单ID不能为空");
            errorResponse.put("data", null);
            return ResponseEntity.badRequest().body(errorResponse);
        }

        try {
            // 继续参数校验
            if (request.getGoodsCode() == null || request.getGoodsCode().trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("code", 500);
                errorResponse.put("msg", "产品编码不能为空");
                errorResponse.put("data", null);
                return ResponseEntity.badRequest().body(errorResponse);
            }
            if (request.getNodeCode() == null || request.getNodeCode().trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("code", 500);
                errorResponse.put("msg", "节点编码不能为空");
                errorResponse.put("data", null);
                return ResponseEntity.badRequest().body(errorResponse);
            }
            if (request.getSampleCodeList() == null || request.getSampleCodeList().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("code", 500);
                errorResponse.put("msg", "样本编码列表不能为空");
                errorResponse.put("data", null);
                return ResponseEntity.badRequest().body(errorResponse);
            }
            if (request.getExperimentResult() == null || request.getExperimentResult().trim().isEmpty()) {
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("code", 500);
                errorResponse.put("msg", "实验结果不能为空");
                errorResponse.put("data", null);
                return ResponseEntity.badRequest().body(errorResponse);
            }

            // 检查样本确认状态
            try {
                List<SampleInfo> confirmedSamples = sampleInfoMapper.selectConfirmedStatusByCodes(request.getSampleCodeList());
                for (String sampleCode : request.getSampleCodeList()) {
                    boolean isConfirmed = confirmedSamples.stream()
                            .anyMatch(sample -> sample.getSamplerCode().equals(sampleCode) && sample.getConfirmed() != null && sample.getConfirmed() == 1);
                    if (!isConfirmed) {
                        log.warn("样本 {} 未确认接收，无法提交实验结果", sampleCode);
                        Map<String, Object> errorResponse = new HashMap<>();
                        errorResponse.put("code", 500);
                        errorResponse.put("msg", "样本 " + sampleCode + " 未确认接收，无法提交实验结果");
                        errorResponse.put("data", null);
                        return ResponseEntity.badRequest().body(errorResponse);
                    }
                }
            } catch (Exception e) {
                log.error("检查样本确认状态失败", e);
                Map<String, Object> errorResponse = new HashMap<>();
                errorResponse.put("code", 500);
                errorResponse.put("msg", "系统异常：无法验证样本确认状态");
                errorResponse.put("data", null);
                return ResponseEntity.status(500).body(errorResponse);
            }

            // 调用服务保存实验结果，获取LIMS原始响应
            Object limsResponse = experimentResultService.saveExperimentResult(request);
            log.info("LIMS原始响应: {}", limsResponse);

            // 检查LIMS API的响应是否成功（用于内部业务逻辑处理）
            boolean isSuccess = false;
            if (limsResponse instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> responseMap = (Map<String, Object>) limsResponse;
                Object success = responseMap.get("success");
                Object code = responseMap.get("code");

                if (success != null && Boolean.TRUE.equals(success)) {
                    isSuccess = true;
                    log.info("通过success字段判断为成功");
                } else if (code != null && "0".equals(code.toString())) {
                    isSuccess = true;
                    log.info("通过code字段判断为成功");
                } else {
                    log.warn("LIMS响应判断为失败 - success: {}, code: {}", success, code);
                }
            }

            if (isSuccess) {
                log.info("实验结果保存成功：{}", limsResponse);

                // 检查该订单的实验类型样本是否都已完成，如果是则更新ServiceBill状态为3-服务完成
                // 备用样本不影响流程结束判断
                try {
                    Long serviceBillId = Long.parseLong(request.getServiceBillId());
                    ServiceBill serviceBill = serviceBillMapper.selectByServiceBillId(serviceBillId);
                    if (serviceBill != null) {
                        log.info("开始检查订单 {} 的完成状态，当前订单状态: {}", serviceBillId, serviceBill.getStatus());
                        
                        // 查询该订单下的仅实验类型样本（samplePurpose=true）
                        List<SampleInfo> experimentSamples = sampleInfoMapper.selectExperimentSamplesByServiceBillId(serviceBillId);

                        if (experimentSamples.isEmpty()) {
                            log.warn("该订单没有实验类型样本，serviceBillId: {}", serviceBillId);
                        } else {
                            log.info("订单 {} 共有 {} 个实验类型样本", serviceBillId, experimentSamples.size());
                            
                            // 详细记录每个样本的状态
                            for (SampleInfo sample : experimentSamples) {
                                log.info("样本 {} 完成状态: stopBindSampleCode = {}", 
                                    sample.getSamplerCode(), sample.getStopBindSampleCode());
                            }
                            
                            // 检查是否所有实验类型样本都已完成（stopBindSampleCode = 1）
                            boolean allExperimentSamplesCompleted = experimentSamples.stream()
                                    .allMatch(sample -> sample.getStopBindSampleCode() != null && sample.getStopBindSampleCode() == 1);

                            if (allExperimentSamplesCompleted) {
                                log.info("所有实验类型样本已完成，准备更新订单状态为服务完成");
                                serviceBill.setStatus(3); // 3-服务完成
                                serviceBill.setUpdatedAt(LocalDateTime.now()); // 设置更新时间
                                int updateResult = serviceBillMapper.updateServiceBill(serviceBill);
                                if (updateResult > 0) {
                                    log.info("✅ ServiceBill状态已成功更新为服务完成，serviceBillId: {}，实验样本数量: {}",
                                            serviceBillId, experimentSamples.size());
                                } else {
                                    log.error("❌ ServiceBill状态更新失败，serviceBillId: {}", serviceBillId);
                                }
                            } else {
                                long completedCount = experimentSamples.stream()
                                        .mapToLong(sample -> (sample.getStopBindSampleCode() != null && sample.getStopBindSampleCode() == 1) ? 1 : 0)
                                        .sum();
                                log.info("还有实验类型样本未完成，暂不更新ServiceBill状态，serviceBillId: {}，已完成: {}/{}",
                                        serviceBillId, completedCount, experimentSamples.size());
                                
                                // 列出未完成的样本
                                List<String> incompleteSamples = experimentSamples.stream()
                                        .filter(sample -> sample.getStopBindSampleCode() == null || sample.getStopBindSampleCode() != 1)
                                        .map(SampleInfo::getSamplerCode)
                                        .toList();
                                log.info("未完成的样本列表: {}", incompleteSamples);
                            }
                        }
                    } else {
                        log.warn("未找到对应的ServiceBill，serviceBillId: {}", serviceBillId);
                    }
                } catch (Exception e) {
                    log.error("更新ServiceBill状态失败，serviceBillId: {}", request.getServiceBillId(), e);
                    // 不影响实验结果保存的成功响应
                }

                // 🔥 实验结果提交成功后，使用统一缓存服务同步更新Redis缓存
                try {
                    Long serviceBillId = Long.parseLong(request.getServiceBillId());
                    
                    // 1. 清除涉及的样本缓存（样本已提交实验结果）
                    for (String sampleCode : request.getSampleCodeList()) {
                        unifiedCacheService.evictSampleCache(sampleCode);
                        log.info("已清除样本缓存，samplerCode: {}", sampleCode);
                    }
                    
                    // 2. 清除该订单相关的所有缓存（订单+样本）
                    unifiedCacheService.evictOrderRelatedCaches(serviceBillId);
                    log.info("已清除订单相关的所有缓存，serviceBillId: {}", serviceBillId);
                    
                    // 3. 强制清除所有分页缓存，确保状态变更后分页数据完全同步
                    unifiedCacheService.evictAllPageCaches();
                    log.info("已强制清除所有分页缓存，serviceBillId: {}", serviceBillId);
                    
                    log.info("实验结果提交后Redis缓存同步更新完成，serviceBillId: {}，使用统一缓存服务", serviceBillId);
                    
                } catch (Exception e) {
                    log.error("实验结果提交后Redis缓存同步更新失败，serviceBillId: {}", request.getServiceBillId(), e);
                    // 不影响实验结果保存的成功响应，只记录错误日志
                }

            }

            // 直接返回LIMS API的原始响应，不做任何二次封装
            return ResponseEntity.ok(limsResponse);

        } catch (Exception e) {
            log.error("保存实验结果异常", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("code", 500);
            errorResponse.put("msg", "系统异常：" + e.getMessage());
            errorResponse.put("data", null);
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    /**
     * 事务性保存实验结果接口（带文件上传）
     * 先验证 → 上传文件 → 提交实验结果，如果任何步骤失败则回滚
     *
     * @param serviceBillId 服务单ID
     * @param goodsCode 产品编码
     * @param nodeCode 节点编码
     * @param sampleCodeList 样本编码列表（逗号分隔）
     * @param experimentResultData 实验结果数据（JSON格式）
     * @param needBase64Convert 是否需要base64转换
     * @param files 上传的文件，参数名格式为 file_样本编码
     * @return LIMS原生响应
     */
    @PreAuthorize("hasAuthority('experiment:saveWithFiles')")
    @PostMapping("/saveResultWithFiles")
    public ResponseEntity<Object> saveExperimentResultWithFiles(
            @RequestParam("serviceBillId") String serviceBillId,
            @RequestParam("goodsCode") String goodsCode,
            @RequestParam("nodeCode") String nodeCode,
            @RequestParam("sampleCodeList") String sampleCodeList,
            @RequestParam("experimentResultData") String experimentResultData,
            @RequestParam(value = "needBase64Convert", defaultValue = "false") Boolean needBase64Convert,
            @RequestParam Map<String, MultipartFile> files) {
        
        log.info("接收事务性保存实验结果请求: serviceBillId={}, goodsCode={}, nodeCode={}, sampleCodeList={}", 
                serviceBillId, goodsCode, nodeCode, sampleCodeList);

        // 参数校验
        if (serviceBillId == null || serviceBillId.trim().isEmpty()) {
            return createErrorResponse(500, "服务单ID不能为空");
        }
        if (goodsCode == null || goodsCode.trim().isEmpty()) {
            return createErrorResponse(500, "产品编码不能为空");
        }
        if (nodeCode == null || nodeCode.trim().isEmpty()) {
            return createErrorResponse(500, "节点编码不能为空");
        }
        if (sampleCodeList == null || sampleCodeList.trim().isEmpty()) {
            return createErrorResponse(500, "样本编码列表不能为空");
        }
        if (experimentResultData == null || experimentResultData.trim().isEmpty()) {
            return createErrorResponse(500, "实验结果数据不能为空");
        }

        // 解析样本编码列表
        List<String> sampleCodes;
        try {
            sampleCodes = List.of(sampleCodeList.split(","));
        } catch (Exception e) {
            return createErrorResponse(500, "样本编码列表格式错误");
        }

        // 存储上传成功的文件URL，用于失败时清理
        Map<String, String> uploadedFileUrls = new HashMap<>();
        
        try {
            // 1. 检查样本确认状态
            List<SampleInfo> confirmedSamples = sampleInfoMapper.selectConfirmedStatusByCodes(sampleCodes);
            for (String sampleCode : sampleCodes) {
                boolean isConfirmed = confirmedSamples.stream()
                        .anyMatch(sample -> sample.getSamplerCode().equals(sampleCode) && 
                                 sample.getConfirmed() != null && sample.getConfirmed() == 1);
                if (!isConfirmed) {
                    log.warn("样本 {} 未确认接收，无法提交实验结果", sampleCode);
                    return createErrorResponse(500, "样本 " + sampleCode + " 未确认接收，无法提交实验结果");
                }
            }

            // 2. 上传文件
            log.info("开始上传文件，文件数量: {}", files.size());
            for (Map.Entry<String, MultipartFile> entry : files.entrySet()) {
                String paramName = entry.getKey();
                MultipartFile file = entry.getValue();
                
                // 解析参数名，格式为 file_样本编码
                if (!paramName.startsWith("file_")) {
                    continue; // 跳过非文件参数
                }
                
                String sampleCode = paramName.substring(5); // 去掉 "file_" 前缀
                if (!sampleCodes.contains(sampleCode)) {
                    log.warn("文件对应的样本编码 {} 不在样本列表中，跳过", sampleCode);
                    continue;
                }

                if (file.isEmpty()) {
                    log.warn("样本 {} 的文件为空，跳过", sampleCode);
                    continue;
                }

                try {
                    // 生成文件名和对象键
                    String timestampFilename = fileStorageService.generateTimestampFilename(file.getOriginalFilename());
                    String objectKey = fileStorageService.generateObjectKey("reports", timestampFilename);

                    // 上传文件（失败时直接抛出异常）
                    fileStorageService.uploadFile(file.getInputStream(), objectKey, file.getSize());
                    String fileUrl = fileStorageService.generateFileUrl(objectKey);
                    uploadedFileUrls.put(sampleCode, fileUrl);
                    log.info("文件上传成功: 样本={}, 文件={}, URL={}", sampleCode, file.getOriginalFilename(), fileUrl);
                } catch (Exception e) {
                    log.error("样本 {} 的文件上传失败: {}", sampleCode, e.getMessage(), e);
                    // 清理已上传的文件
                    cleanupUploadedFiles(uploadedFileUrls);

                    // 根据异常类型给出更具体的提示
                    String errorMsg = e.getMessage();
                    String tip;
                    if (errorMsg != null && errorMsg.contains("Access Denied")) {
                        tip = "阿里云OSS鉴权失败，请检查 accessKeyId/accessKeySecret 配置";
                    } else if (errorMsg != null && errorMsg.contains("NoSuchBucket")) {
                        tip = "阿里云OSS存储桶不存在，请检查 bucket-name 配置";
                    } else if (errorMsg != null && (errorMsg.contains("timeout") || errorMsg.contains("Timeout"))) {
                        tip = "文件上传超时，请检查网络连接或文件大小";
                    } else if (file != null && file.getSize() > 50 * 1024 * 1024) {
                        tip = "文件过大（超过50MB），请压缩后重新上传";
                    } else {
                        tip = "请检查阿里云OSS配置（endpoint/bucket-name）及网络连接";
                    }
                    return createErrorResponse(500, "文件上传失败: " + e.getMessage() + "。" + tip);
                }
            }

            // 3. 更新实验结果数据，添加文件URL
            String updatedExperimentResult = updateExperimentResultWithFileUrls(experimentResultData, uploadedFileUrls);
            
            // 4. 构建实验结果请求
            ExperimentResultRequest request = new ExperimentResultRequest();
            request.setServiceBillId(serviceBillId);
            request.setGoodsCode(goodsCode);
            request.setNodeCode(nodeCode);
            request.setSampleCodeList(sampleCodes);
            request.setExperimentResult(updatedExperimentResult);
            request.setNeedBase64Convert(needBase64Convert);

            // 5. 提交实验结果
            log.info("开始提交实验结果到LIMS");
            Object limsResponse = experimentResultService.saveExperimentResult(request);
            log.info("LIMS原始响应: {}", limsResponse);

            // 6. 检查LIMS响应
            boolean isSuccess = checkLimsResponseSuccess(limsResponse);
            
            if (!isSuccess) {
                log.error("LIMS实验结果提交失败，清理已上传的文件");
                // 清理已上传的文件
                cleanupUploadedFiles(uploadedFileUrls);
                // 返回LIMS的原始错误响应
                return ResponseEntity.ok(limsResponse);
            }

            // 7. 成功后的后续处理（更新样本状态、订单状态、清理缓存等）
            handleSuccessfulSubmission(request, uploadedFileUrls.size());

            log.info("事务性实验结果提交成功，文件数量: {}", uploadedFileUrls.size());
            return ResponseEntity.ok(limsResponse);

        } catch (Exception e) {
            log.error("事务性保存实验结果异常", e);
            // 清理已上传的文件
            cleanupUploadedFiles(uploadedFileUrls);
            return createErrorResponse(500, "系统异常：" + e.getMessage());
        }
    }

    /**
     * 创建错误响应
     */
    private ResponseEntity<Object> createErrorResponse(int code, String message) {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("code", code);
        errorResponse.put("msg", message);
        errorResponse.put("data", null);
        return ResponseEntity.badRequest().body(errorResponse);
    }

    /**
     * 检查LIMS响应是否成功
     */
    private boolean checkLimsResponseSuccess(Object limsResponse) {
        if (limsResponse instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> responseMap = (Map<String, Object>) limsResponse;
            Object success = responseMap.get("success");
            Object code = responseMap.get("code");

            if (success != null && Boolean.TRUE.equals(success)) {
                return true;
            } else if (code != null && "0".equals(code.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 更新实验结果数据，添加文件URL
     */
    private String updateExperimentResultWithFileUrls(String originalData, Map<String, String> fileUrls) {
        try {
            if (fileUrls.isEmpty()) {
                return originalData;
            }
            
            log.info("开始更新实验结果数据，原始数据: {}", originalData);
            log.info("文件URL映射: {}", fileUrls);
            
            // 使用Jackson解析JSON数组
            JsonNode rootNode = objectMapper.readTree(originalData);
            
            if (rootNode.isArray()) {
                ArrayNode arrayNode = (ArrayNode) rootNode;
                
                // 遍历数组中的每个元素
                for (JsonNode itemNode : arrayNode) {
                    if (itemNode.isObject()) {
                        ObjectNode objectNode = (ObjectNode) itemNode;
                        
                        // 获取样本编码
                        JsonNode sampleCodeNode = objectNode.get("sampleCode");
                        if (sampleCodeNode != null && sampleCodeNode.isTextual()) {
                            String sampleCode = sampleCodeNode.asText();
                            
                            // 如果有对应的文件URL，则更新reportAddress字段
                            if (fileUrls.containsKey(sampleCode)) {
                                String fileUrl = fileUrls.get(sampleCode);
                                objectNode.put("reportAddress", fileUrl);
                                log.info("已更新样本 {} 的reportAddress字段: {}", sampleCode, fileUrl);
                            }
                        }
                    }
                }
                
                // 将更新后的JSON转换回字符串
                String updatedData = objectMapper.writeValueAsString(arrayNode);
                log.info("实验结果数据更新完成，更新后数据: {}", updatedData);
                return updatedData;
                
            } else {
                log.warn("实验结果数据不是JSON数组格式，无法更新: {}", originalData);
                return originalData;
            }
            
        } catch (Exception e) {
            log.error("更新实验结果数据失败，使用原始数据", e);
            return originalData;
        }
    }

    /**
     * 清理已上传的文件
     */
    private void cleanupUploadedFiles(Map<String, String> uploadedFileUrls) {
        if (uploadedFileUrls.isEmpty()) {
            return;
        }
        
        log.info("开始清理已上传的文件，数量: {}", uploadedFileUrls.size());
        for (Map.Entry<String, String> entry : uploadedFileUrls.entrySet()) {
            try {
                String sampleCode = entry.getKey();
                String fileUrl = entry.getValue();
                
                // 从URL中提取对象键
                String objectKey = fileStorageService.extractObjectKeyFromUrl(fileUrl);
                if (objectKey != null) {
                    boolean deleted = fileStorageService.deleteFile(objectKey);
                    if (deleted) {
                        log.info("文件删除成功: 样本={}, URL={}", sampleCode, fileUrl);
                    } else {
                        log.warn("文件删除失败: 样本={}, URL={}", sampleCode, fileUrl);
                    }
                } else {
                    log.warn("无法提取对象键，跳过删除: 样本={}, URL={}", sampleCode, fileUrl);
                }
            } catch (Exception e) {
                log.error("清理文件失败", e);
            }
        }
    }

    /**
     * 处理成功提交后的逻辑
     */
    private void handleSuccessfulSubmission(ExperimentResultRequest request, int fileCount) {
        try {
            // 1) 增加提交次数（submission_count）用于标记已提交，而不是将样本标为终止
            try {
                for (String sampleCode : request.getSampleCodeList()) {
                    try {
                        sampleInfoMapper.incrementSubmissionCount(sampleCode);
                        log.info("样本 {} 的 submission_count 已 +1", sampleCode);
                    } catch (Exception ex) {
                        log.warn("增加样本 {} submission_count 失败: {}", sampleCode, ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                log.warn("批量增加样本 submission_count 失败: {}", ex.getMessage());
            }

            // 2) 检查订单完成状态并更新
            Long serviceBillId = Long.parseLong(request.getServiceBillId());
            updateServiceBillStatusIfAllCompleted(serviceBillId);

            // 清理缓存
            clearRelatedCaches(request, serviceBillId);

        } catch (Exception e) {
            log.error("处理成功提交后的逻辑失败", e);
        }
    }

    /**
     * 更新订单状态（如果所有实验样本都完成）
     */
    private void updateServiceBillStatusIfAllCompleted(Long serviceBillId) {
        try {
            ServiceBill serviceBill = serviceBillMapper.selectByServiceBillId(serviceBillId);
            if (serviceBill != null) {
                List<SampleInfo> experimentSamples = sampleInfoMapper.selectExperimentSamplesByServiceBillId(serviceBillId);
                
                if (!experimentSamples.isEmpty()) {
                    // 将完成判断改为基于提交次数：submissionCount > 0 表示该样本已提交实验结果
                    boolean allCompleted = experimentSamples.stream()
                            .allMatch(sample -> sample.getSubmissionCount() != null && sample.getSubmissionCount() > 0);
                    
                    if (allCompleted) {
                        serviceBill.setStatus(3); // 3-服务完成
                        serviceBill.setUpdatedAt(LocalDateTime.now());
                        int updateResult = serviceBillMapper.updateServiceBill(serviceBill);
                        if (updateResult > 0) {
                            log.info("✅ ServiceBill状态已更新为服务完成，serviceBillId: {}", serviceBillId);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("更新ServiceBill状态失败", e);
        }
    }

    /**
     * 清理相关缓存
     */
    private void clearRelatedCaches(ExperimentResultRequest request, Long serviceBillId) {
        try {
            // 清除样本缓存
            for (String sampleCode : request.getSampleCodeList()) {
                unifiedCacheService.evictSampleCache(sampleCode);
            }
            
            // 清除订单相关缓存
            unifiedCacheService.evictOrderRelatedCaches(serviceBillId);
            unifiedCacheService.evictAllPageCaches();
            
            log.info("实验结果提交后Redis缓存同步更新完成，serviceBillId: {}", serviceBillId);
        } catch (Exception e) {
            log.error("清理缓存失败", e);
        }
    }


}
