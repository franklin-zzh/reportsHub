package com.fmtsw.service.impl;

import com.fmtsw.dto.OrderExportDto;
import com.fmtsw.entity.*;
import com.fmtsw.mapper.*;
import com.fmtsw.service.OrderExportService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import com.fmtsw.util.AgeUtils;
import com.fmtsw.util.DateTimeUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 订单导出服务实现类 - 导出19个字段（在快递单号后增加医院ID和送检科室）
 * 性能优化版本：使用批量查询替代N+1查询
 */
@Service
@Slf4j
public class OrderExportServiceImpl implements OrderExportService {
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    
    @Autowired
    private ServiceBillMapper serviceBillMapper;
    
    @Autowired
    private SampleInfoMapper sampleInfoMapper;
    
    @Autowired
    private ServiceItemMapper serviceItemMapper;
    
    @Autowired
    private HospitalOrderThirdpartyMapper hospitalOrderThirdpartyMapper;
    
    @Override
    public ResponseEntity<byte[]> exportSingleOrderToExcel(Long serviceBillId) {
        try {
            log.info("开始导出单个订单，serviceBillId: {}", serviceBillId);
            
            if (serviceBillId == null || serviceBillId <= 0) {
                throw new IllegalArgumentException("服务单ID不能为空或无效");
            }
            
            // 使用批量查询方法（即使只有一个订单）
            List<Long> serviceBillIds = List.of(serviceBillId);
            List<OrderExportDto> orders = buildOrderExportDataBatch(serviceBillIds);
            
            if (orders.isEmpty()) {
                throw new RuntimeException("未找到订单数据，serviceBillId: " + serviceBillId);
            }
            
            // 生成Excel文件
            byte[] excelData = generateExcelFile(orders);
            
            // 设置文件名
            String fileName = "订单详情_" + serviceBillId + "_" + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
            
            return createExcelResponse(excelData, fileName);
            
        } catch (Exception e) {
            log.error("导出单个订单失败，serviceBillId: {}", serviceBillId, e);
            throw new RuntimeException("导出订单失败: " + e.getMessage(), e);
        }
    }
    
    @Override
    public ResponseEntity<byte[]> exportOrdersToExcel(List<Long> serviceBillIds) {
        try {
            log.info("开始批量导出订单，订单数量: {}", serviceBillIds != null ? serviceBillIds.size() : 0);
            
            if (serviceBillIds == null || serviceBillIds.isEmpty()) {
                return exportAllOrdersToExcel();
            }
            
            // 使用批量查询方法
            List<OrderExportDto> orders = buildOrderExportDataBatch(serviceBillIds);
            
            // 生成Excel文件
            byte[] excelData = generateExcelFile(orders);
            
            // 设置文件名
            String fileName = "批量订单导出_" + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
            
            return createExcelResponse(excelData, fileName);
            
        } catch (Exception e) {
            log.error("批量导出订单失败", e);
            throw new RuntimeException("导出订单失败: " + e.getMessage(), e);
        }
    }
    
    @Override
    public ResponseEntity<byte[]> exportAllOrdersToExcel() {
        try {
            log.info("开始导出所有订单");
            
            // 获取所有订单ID
            List<ServiceBill> allServiceBills = serviceBillMapper.selectAllServiceBills();
            List<Long> serviceBillIds = allServiceBills.stream()
                    .map(ServiceBill::getServiceBillId)
                    .collect(Collectors.toList());
            
            // 使用批量查询方法
            List<OrderExportDto> orders = buildOrderExportDataBatch(serviceBillIds);
            
            // 生成Excel文件
            byte[] excelData = generateExcelFile(orders);
            
            // 设置文件名
            String fileName = "全部订单导出_" + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
            
            return createExcelResponse(excelData, fileName);
            
        } catch (Exception e) {
            log.error("导出所有订单失败", e);
            throw new RuntimeException("导出订单失败: " + e.getMessage(), e);
        }
    }
    
    @Override
    public ResponseEntity<byte[]> exportOrdersByTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        try {
            log.info("开始按时间范围导出订单，开始时间: {}, 结束时间: {}", startTime, endTime);
            
            if (startTime == null || endTime == null) {
                throw new IllegalArgumentException("开始时间和结束时间不能为空");
            }
            
            if (startTime.isAfter(endTime)) {
                throw new IllegalArgumentException("开始时间不能晚于结束时间");
            }
            
            // 根据时间范围查询订单
            List<ServiceBill> serviceBills = serviceBillMapper.selectByCreatedTimeRange(startTime, endTime);
            List<Long> serviceBillIds = serviceBills.stream()
                    .map(ServiceBill::getServiceBillId)
                    .collect(Collectors.toList());
            
            if (serviceBillIds.isEmpty()) {
                log.warn("指定时间范围内未找到订单，开始时间: {}, 结束时间: {}", startTime, endTime);
                throw new RuntimeException("指定时间范围内未找到订单");
            }
            
            // 使用批量查询方法
            List<OrderExportDto> orders = buildOrderExportDataBatch(serviceBillIds);
            
            // 生成Excel文件
            byte[] excelData = generateExcelFile(orders);
            
            // 设置文件名（包含时间范围）
            String timeRangeStr = startTime.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "_" + 
                                 endTime.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            String fileName = "订单导出_" + timeRangeStr + "_" + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
            
            return createExcelResponse(excelData, fileName);
            
        } catch (Exception e) {
            log.error("按时间范围导出订单失败，开始时间: {}, 结束时间: {}", startTime, endTime, e);
            throw new RuntimeException("导出订单失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 批量构建订单导出数据 - 性能优化版本
     * 使用批量查询替代N+1查询，大幅提升性能
     */
    private List<OrderExportDto> buildOrderExportDataBatch(List<Long> serviceBillIds) {
        if (serviceBillIds == null || serviceBillIds.isEmpty()) {
            return new ArrayList<>();
        }
        
        try {
            log.info("开始批量构建订单导出数据，订单数量: {}", serviceBillIds.size());
            long startTime = System.currentTimeMillis();
            
            // 1. 批量查询所有订单基本信息
            List<ServiceBill> serviceBills = serviceBillMapper.selectByServiceBillIds(serviceBillIds);
            Map<Long, ServiceBill> serviceBillMap = serviceBills.stream()
                    .collect(Collectors.toMap(ServiceBill::getServiceBillId, sb -> sb));
            
            // 2. 批量查询所有检测项目
            List<ServiceItem> serviceItems = serviceItemMapper.selectByServiceBillIds(serviceBillIds);
            // 按serviceBillId分组，每个订单取第一个itemId
            Map<Long, Long> serviceBillToFirstItemIdMap = serviceItems.stream()
                    .collect(Collectors.groupingBy(
                            ServiceItem::getServiceBillId,
                            Collectors.collectingAndThen(
                                    Collectors.toList(),
                                    list -> list.isEmpty() ? null : list.get(0).getItemId()
                            )
                    ));
            
            // 3. 批量查询所有样本信息（基于itemId）
            List<Long> itemIds = serviceItems.stream()
                    .map(ServiceItem::getItemId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            
            Map<Long, SampleInfo> itemIdToFirstSampleMap = new HashMap<>();
            Map<Long, LocalDateTime> serviceBillToLatestReportTimeMap = new HashMap<>();
            if (!itemIds.isEmpty()) {
                List<SampleInfo> samples = sampleInfoMapper.selectByItemIds(itemIds);
                // 按itemId分组，每个item取第一个样本
                itemIdToFirstSampleMap = samples.stream()
                        .collect(Collectors.groupingBy(
                                SampleInfo::getItemId,
                                Collectors.collectingAndThen(
                                        Collectors.toList(),
                                        list -> list.isEmpty() ? null : list.get(0)
                                )
                        ));
                
                // 构建每个订单的最新报告时间映射
                Map<Long, Long> itemIdToServiceBillIdMap = serviceItems.stream()
                        .collect(Collectors.toMap(ServiceItem::getItemId, ServiceItem::getServiceBillId, (a, b) -> a));
                for (SampleInfo sample : samples) {
                    if (sample.getReportTime() != null && sample.getItemId() != null) {
                        Long sbId = itemIdToServiceBillIdMap.get(sample.getItemId());
                        if (sbId != null) {
                            LocalDateTime current = serviceBillToLatestReportTimeMap.get(sbId);
                            if (current == null || sample.getReportTime().isAfter(current)) {
                                serviceBillToLatestReportTimeMap.put(sbId, sample.getReportTime());
                            }
                        }
                    }
                }
            }
            
            // 4. 批量查询所有院内信息
            List<HospitalOrderThirdparty> hospitalInfos = hospitalOrderThirdpartyMapper.selectByServiceBillIds(serviceBillIds);
            Map<Long, HospitalOrderThirdparty> hospitalInfoMap = hospitalInfos.stream()
                    .collect(Collectors.toMap(HospitalOrderThirdparty::getServiceBillId, h -> h));
            
            // 5. 批量构建导出数据（在内存中组装）
            List<OrderExportDto> orders = new ArrayList<>(serviceBillIds.size());
            
            // 缓存JSON解析结果，避免重复解析
            Map<String, JsonNode> jsonCache = new HashMap<>();
            
            for (Long serviceBillId : serviceBillIds) {
                ServiceBill serviceBill = serviceBillMap.get(serviceBillId);
                if (serviceBill == null) {
                    log.warn("未找到订单，serviceBillId: {}", serviceBillId);
                    continue;
                }
                
                // 获取第一个检测项目的第一个样本
                Long firstItemId = serviceBillToFirstItemIdMap.get(serviceBillId);
                SampleInfo firstSample = (firstItemId != null) ? itemIdToFirstSampleMap.get(firstItemId) : null;
                
                // 获取院内信息
                HospitalOrderThirdparty hospitalInfo = hospitalInfoMap.get(serviceBillId);
                
                // 获取该订单的最新报告时间
                LocalDateTime latestReportTime = serviceBillToLatestReportTimeMap.get(serviceBillId);
                
                // 构建导出DTO
                OrderExportDto dto = buildOrderExportDto(
                        serviceBill, 
                        firstSample, 
                        hospitalInfo, 
                        latestReportTime,
                        jsonCache
                );
                
                if (dto != null) {
                    orders.add(dto);
                }
            }
            
            long endTime = System.currentTimeMillis();
            log.info("批量构建订单导出数据完成，订单数量: {}，耗时: {}ms", orders.size(), (endTime - startTime));
            
            return orders;
            
        } catch (Exception e) {
            log.error("批量构建订单导出数据失败", e);
            return new ArrayList<>();
        }
    }
    
    /**
     * 构建单个订单导出DTO - 优化版本（使用JSON缓存）
     */
    private OrderExportDto buildOrderExportDto(
            ServiceBill serviceBill,
            SampleInfo firstSample,
            HospitalOrderThirdparty hospitalInfo,
            LocalDateTime latestReportTime,
            Map<String, JsonNode> jsonCache) {
        
        try {
            OrderExportDto dto = new OrderExportDto();
            
            // 1. 序号（自动生成，在Excel生成时设置）
            dto.setSequenceNumber("");
            
            // 2. 订单编号 - 使用serviceBillId
            dto.setOrderNumber(serviceBill.getServiceBillId() != null ? serviceBill.getServiceBillId().toString() : "");
            
            // 3. 快递到达日期 - 使用样本接收时间
            if (firstSample != null && firstSample.getSampleReceiveTime() != null) {
                dto.setExpressArrivalDate(formatDateTime(firstSample.getSampleReceiveTime()));
            } else {
                dto.setExpressArrivalDate("");
            }
            
            // 4. 快递单号 - 手动填写，不导出
            dto.setExpressTrackingNumber("");
            
            // 5. 医院ID - 使用hospitalId
            dto.setHospitalId(serviceBill.getHospitalId() != null ? serviceBill.getHospitalId() : "");
            
            // 6. 送检科室 - 从临床信息json串中取出"送检科室"
            dto.setSubmittingDepartment(extractFromClinicalInfo(serviceBill.getClinicalInfoData(), "送检科室", jsonCache));
            
            // 7. 样本管编码 - 使用samplerCode
            if (firstSample != null) {
                dto.setSampleTubeCode(firstSample.getSamplerCode() != null ? firstSample.getSamplerCode() : "");
            } else {
                dto.setSampleTubeCode("");
            }
            
            // 8. 采集时间 - 使用timeSampling
            if (firstSample != null && firstSample.getTimeSampling() != null) {
                dto.setCollectionTime(formatDateTime(firstSample.getTimeSampling()));
            } else {
                dto.setCollectionTime("");
            }
            
            // 9. 样本对应机构 - 使用labName
            dto.setSampleCorrespondingInstitution(serviceBill.getLabName() != null ? serviceBill.getLabName() : "");
            
            // 10. 业务员 - 手动填写，不导出
            dto.setSalesperson("");
            
            // 11. 姓名 - 使用patientName
            dto.setPatientName(serviceBill.getPatientName() != null ? serviceBill.getPatientName() : "");
            
            // 12. 性别 - 使用sexText
            dto.setGender(convertSexToText(serviceBill.getSex()));
            
            // 13. 年龄 - 智能计算：如果已填写则导出，未填写则通过当前时间减去出生日期计算
            dto.setAge(calculateAge(hospitalInfo, serviceBill));
            
            // 14. 身高 - 从临床信息json串中取出"身高(cm)"
            dto.setHeight(extractFromClinicalInfo(serviceBill.getClinicalInfoData(), "身高(cm)", jsonCache));
            
            // 15. 体重 - 从临床信息json串中取出"体重(kg)"
            dto.setWeight(extractFromClinicalInfo(serviceBill.getClinicalInfoData(), "体重(kg)", jsonCache));
            
            // 16. 送检号码 - 手动填写，不导出
            dto.setSubmissionNumber("");
            
            // 17. 检测项目 - 固定值：肠道微生态肠菌16s检测
            dto.setTestItem("肠道微生态肠菌16s检测");
            
            // 18. 疾病信息 - 从临床信息json串中取出"疾病信息"
            dto.setDiseaseInformation(extractFromClinicalInfo(serviceBill.getClinicalInfoData(), "疾病信息", jsonCache));
            
            // 19. 出报告日期 - 使用订单下所有样本中最新的reportTime
            if (latestReportTime != null) {
                dto.setReportDate(formatDateTime(latestReportTime));
            } else {
                dto.setReportDate("");
            }
            
            // 20. 是否出报告 - 手动填写，不导出
            dto.setWhetherToGenerateReport("");
            
            return dto;
            
        } catch (Exception e) {
            log.error("构建订单导出数据失败，serviceBillId: {}", serviceBill.getServiceBillId(), e);
            return null;
        }
    }
    
    /**
     * 生成Excel文件 - 优化版本（减少样式创建次数）
     */
    private byte[] generateExcelFile(List<OrderExportDto> orders) throws Exception {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("订单导出");
        
        // 创建标题样式（只创建一次）
        CellStyle titleStyle = workbook.createCellStyle();
        Font titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 12);
        titleStyle.setFont(titleFont);
        titleStyle.setAlignment(HorizontalAlignment.CENTER);
        titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        titleStyle.setBorderTop(BorderStyle.THIN);
        titleStyle.setBorderBottom(BorderStyle.THIN);
        titleStyle.setBorderLeft(BorderStyle.THIN);
        titleStyle.setBorderRight(BorderStyle.THIN);
        
        // 创建数据样式（只创建一次）
        CellStyle dataStyle = workbook.createCellStyle();
        dataStyle.setAlignment(HorizontalAlignment.LEFT);
        dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        dataStyle.setBorderTop(BorderStyle.THIN);
        dataStyle.setBorderBottom(BorderStyle.THIN);
        dataStyle.setBorderLeft(BorderStyle.THIN);
        dataStyle.setBorderRight(BorderStyle.THIN);
        
        // 创建标题行
        Row titleRow = sheet.createRow(0);
        String[] headers = {
            "序号", "订单编号", "快递到达日期", "快递单号", "医院ID", "送检科室", "样本管编码", "采集时间", 
            "样本对应机构", "业务员", "姓名", "性别", "年龄",
            "身高", "体重", "送检号码", "检测项目", "疾病信息", "是否出报告", "出报告日期"
        };
        
        for (int i = 0; i < headers.length; i++) {
            Cell cell = titleRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(titleStyle);
        }
        
        // 填充数据（批量设置样式）
        for (int i = 0; i < orders.size(); i++) {
            OrderExportDto order = orders.get(i);
            Row dataRow = sheet.createRow(i + 1);
            
            // 设置序号
            Cell cell0 = dataRow.createCell(0);
            cell0.setCellValue(i + 1);
            cell0.setCellStyle(dataStyle);
            
            Cell cell1 = dataRow.createCell(1);
            cell1.setCellValue(order.getOrderNumber());
            cell1.setCellStyle(dataStyle);
            
            Cell cell2 = dataRow.createCell(2);
            cell2.setCellValue(order.getExpressArrivalDate());
            cell2.setCellStyle(dataStyle);
            
            Cell cell3 = dataRow.createCell(3);
            cell3.setCellValue(order.getExpressTrackingNumber());
            cell3.setCellStyle(dataStyle);
            
            Cell cell4 = dataRow.createCell(4);
            cell4.setCellValue(order.getHospitalId());
            cell4.setCellStyle(dataStyle);
            
            Cell cell5 = dataRow.createCell(5);
            cell5.setCellValue(order.getSubmittingDepartment());
            cell5.setCellStyle(dataStyle);
            
            Cell cell6 = dataRow.createCell(6);
            cell6.setCellValue(order.getSampleTubeCode());
            cell6.setCellStyle(dataStyle);
            
            Cell cell7 = dataRow.createCell(7);
            cell7.setCellValue(order.getCollectionTime());
            cell7.setCellStyle(dataStyle);
            
            Cell cell8 = dataRow.createCell(8);
            cell8.setCellValue(order.getSampleCorrespondingInstitution());
            cell8.setCellStyle(dataStyle);
            
            Cell cell9 = dataRow.createCell(9);
            cell9.setCellValue(order.getSalesperson());
            cell9.setCellStyle(dataStyle);
            
            Cell cell10 = dataRow.createCell(10);
            cell10.setCellValue(order.getPatientName());
            cell10.setCellStyle(dataStyle);
            
            Cell cell11 = dataRow.createCell(11);
            cell11.setCellValue(order.getGender());
            cell11.setCellStyle(dataStyle);
            
            Cell cell12 = dataRow.createCell(12);
            cell12.setCellValue(order.getAge());
            cell12.setCellStyle(dataStyle);
            
            Cell cell13 = dataRow.createCell(13);
            cell13.setCellValue(order.getHeight());
            cell13.setCellStyle(dataStyle);
            
            Cell cell14 = dataRow.createCell(14);
            cell14.setCellValue(order.getWeight());
            cell14.setCellStyle(dataStyle);
            
            Cell cell15 = dataRow.createCell(15);
            cell15.setCellValue(order.getSubmissionNumber());
            cell15.setCellStyle(dataStyle);
            
            Cell cell16 = dataRow.createCell(16);
            cell16.setCellValue(order.getTestItem());
            cell16.setCellStyle(dataStyle);
            
            Cell cell17 = dataRow.createCell(17);
            cell17.setCellValue(order.getDiseaseInformation());
            cell17.setCellStyle(dataStyle);
            
            Cell cell18 = dataRow.createCell(18);
            cell18.setCellValue(order.getWhetherToGenerateReport());
            cell18.setCellStyle(dataStyle);
            
            Cell cell19 = dataRow.createCell(19);
            cell19.setCellValue(order.getReportDate());
            cell19.setCellStyle(dataStyle);
        }
        
        // 自动调整列宽（优化：只调整一次）
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
            // 设置最小宽度
            int currentWidth = sheet.getColumnWidth(i);
            if (currentWidth < 2000) {
                sheet.setColumnWidth(i, 2000);
            } else if (currentWidth > 8000) {
                // 设置最大宽度
                sheet.setColumnWidth(i, 8000);
            }
        }
        
        // 转换为字节数组
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        return outputStream.toByteArray();
    }
    
    /**
     * 创建Excel响应
     */
    private ResponseEntity<byte[]> createExcelResponse(byte[] excelData, String fileName) throws Exception {
        String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", encodedFileName);
        headers.add("Access-Control-Expose-Headers", "Content-Disposition");
        
        return ResponseEntity.ok()
                .headers(headers)
                .body(excelData);
    }
    
    /**
     * 格式化日期时间
     */
    private String formatDateTime(LocalDateTime dateTime) {
        return DateTimeUtils.formatOrEmpty(dateTime);
    }
    
    /**
     * 转换性别文本
     */
    private String convertSexToText(Integer sex) {
        if (sex == null) return "";
        return switch (sex) {
            case 1 -> "男";
            case 2 -> "女";
            default -> "";
        };
    }
    
    /**
     * 计算年龄 - 使用AgeUtils工具类
     */
    private String calculateAge(HospitalOrderThirdparty hospitalInfo, ServiceBill serviceBill) {
        return AgeUtils.calculateAgeOrEmpty(serviceBill.getTimeBirthday());
    }
    
    /**
     * 从临床信息JSON串中提取指定字段的值 - 优化版本（使用缓存）
     * @param clinicalInfoData 临床信息JSON数据
     * @param fieldName 要提取的字段名
     * @param jsonCache JSON解析缓存，避免重复解析
     * @return 字段值，如果未找到则返回空字符串
     */
    private String extractFromClinicalInfo(String clinicalInfoData, String fieldName, Map<String, JsonNode> jsonCache) {
        try {
            if (clinicalInfoData == null || clinicalInfoData.trim().isEmpty()) {
                return "";
            }
            
            // 从缓存中获取或解析JSON
            JsonNode rootNode = jsonCache.get(clinicalInfoData);
            if (rootNode == null) {
                rootNode = objectMapper.readTree(clinicalInfoData);
                jsonCache.put(clinicalInfoData, rootNode);
            }
            
            // 尝试从根节点直接获取字段
            if (rootNode.has(fieldName)) {
                JsonNode fieldNode = rootNode.get(fieldName);
                if (fieldNode != null && !fieldNode.isNull()) {
                    return fieldNode.asText();
                }
            }
            
            // 尝试从嵌套对象中获取字段
            if (rootNode.isObject()) {
                for (JsonNode node : rootNode) {
                    if (node.isObject() && node.has(fieldName)) {
                        JsonNode fieldNode = node.get(fieldName);
                        if (fieldNode != null && !fieldNode.isNull()) {
                            return fieldNode.asText();
                        }
                    }
                }
            }
            
            return "";
            
        } catch (Exception e) {
            log.warn("从临床信息中提取字段失败，fieldName: {}", fieldName, e);
            return "";
        }
    }
}
