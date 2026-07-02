package com.fmtsw.service.impl;

import com.fmtsw.dto.ExternalOrderQueryCriteria;
import com.fmtsw.dto.ExternalOrderQueryRequest;
import com.fmtsw.dto.HospitalOrderPushRequest;
import com.fmtsw.dto.HospitalOrderPushResponse;
import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;
import com.fmtsw.dto.YoaiOrderDetailResponse;
import com.fmtsw.entity.ExpFields;
import com.fmtsw.entity.HospitalOrderThirdparty;
import com.fmtsw.entity.SampleInfo;
import com.fmtsw.entity.ServiceBill;
import com.fmtsw.entity.ServiceItem;
import com.fmtsw.mapper.ExpFieldsMapper;
import com.fmtsw.mapper.HospitalOrderThirdpartyMapper;
import com.fmtsw.mapper.SampleInfoMapper;
import com.fmtsw.mapper.ServiceBillMapper;
import com.fmtsw.mapper.ServiceItemMapper;
import com.fmtsw.service.OrderInfoService;
import com.fmtsw.service.UnifiedCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fmtsw.util.AgeUtils;
import com.fmtsw.util.DateTimeUtils;
import com.fmtsw.util.IdGenerator;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单信息服务实现类
 */
@Service
@Slf4j
public class OrderInfoServiceImpl implements OrderInfoService {

    @Autowired
    private ServiceBillMapper serviceBillMapper;

    @Autowired
    private ServiceItemMapper serviceItemMapper;

    @Autowired
    private ExpFieldsMapper expFieldsMapper;

    @Autowired
    private HospitalOrderThirdpartyMapper hospitalOrderThirdpartyMapper;

    @Autowired
    private SampleInfoMapper sampleInfoMapper;

    @Autowired
    private UnifiedCacheService unifiedCacheService;

    // 单参数 orderInfoList 方法已移除 - 使用双参数方法或分页方法替代

    /**
     * 多条件查询订单信息列表
     *
     * @param serviceBillId 服务单ID，为null时忽略此条件
     * @param patientName 患者姓名，为null或空字符串时忽略此条件
     * @return 订单信息列表
     */
    @Override
    public List<OrderInfoDto> orderInfoList(Long serviceBillId, String patientName) {
        try {
            // 生成缓存键
            String cacheKey = unifiedCacheService.generateOrderInfoListCacheKey(serviceBillId, patientName);
            
            // 先从缓存获取数据
            List<OrderInfoDto> cachedResult = unifiedCacheService.getOrderInfoListFromCache(cacheKey);
            if (cachedResult != null) {
                log.info("从缓存获取订单信息成功，serviceBillId: {}, patientName: {}, 缓存键: {}, 数据数量: {}", 
                        serviceBillId, patientName, cacheKey, cachedResult.size());
                return cachedResult;
            }
            
            List<OrderInfoDto> result;
            
            // 如果两个条件都为空，查询全部
            if (serviceBillId == null && (patientName == null || patientName.trim().isEmpty())) {
                log.info("查询全部订单信息列表");
                result = queryAllOrderInfo();
            }
            // 如果只有serviceBillId，直接查询
            else if (serviceBillId != null && (patientName == null || patientName.trim().isEmpty())) {
                // 参数验证
                if (serviceBillId <= 0) {
                    log.warn("无效的服务单ID: {}", serviceBillId);
                    return new ArrayList<>();
                }
                log.info("查询指定订单信息，serviceBillId: {}", serviceBillId);
                result = queryOrderInfoById(serviceBillId);
            }
            // 如果只有患者姓名
            else if (serviceBillId == null && patientName != null && !patientName.trim().isEmpty()) {
                log.info("根据患者姓名查询订单信息，patientName: {}", patientName);
                result = queryOrderInfoByPatientName(patientName.trim());
            }
            // 如果两个条件都有，优先按serviceBillId查询，然后过滤患者姓名
            else if (serviceBillId != null && patientName != null && !patientName.trim().isEmpty()) {
                log.info("多条件查询订单信息，serviceBillId: {}, patientName: {}", serviceBillId, patientName);
                List<OrderInfoDto> tempResult = queryOrderInfoById(serviceBillId);
                // 过滤患者姓名
                result = tempResult.stream()
                    .filter(order -> order.getPatientName() != null && 
                            order.getPatientName().contains(patientName.trim()))
                    .collect(Collectors.toList());
            }
            else {
                result = new ArrayList<>();
            }
            
            // 缓存查询结果
            if (result != null) {
                unifiedCacheService.cacheOrderInfoList(cacheKey, result);
                log.info("缓存订单信息成功，serviceBillId: {}, patientName: {}, 缓存键: {}, 数据数量: {}", 
                        serviceBillId, patientName, cacheKey, result.size());
            }
            
            return result;
            
        } catch (Exception e) {
            log.error("多条件查询订单信息失败，serviceBillId: {}, patientName: {}", serviceBillId, patientName, e);
            throw new RuntimeException("查询订单信息失败", e);
        }
    }

    /**
     * 分页查询订单信息列表
     *
     * @param serviceBillId 服务单ID，为null时忽略此条件
     * @param patientName 患者姓名，为null或空字符串时忽略此条件
     * @param page 页码（从1开始）
     * @param size 每页大小
     * @return 分页结果
     */
    @Override
    public PageResult<OrderInfoDto> orderInfoListPage(Long serviceBillId, String patientName, int page, int size) {
        try {
            // 参数验证
            if (page < 1) {
                page = 1;
            }
            if (size < 1) {
                size = 10;
            }
            if (size > 100) {
                size = 100; // 限制最大每页数量
            }

            // 生成缓存键
            String cacheKey = unifiedCacheService.generatePageCacheKey(serviceBillId, patientName, page, size);
            
            // 先从缓存获取数据
            PageResult<OrderInfoDto> cachedResult = unifiedCacheService.getPageResultFromCache(cacheKey);
            if (cachedResult != null) {
                log.info("从缓存获取分页结果成功，serviceBillId: {}, patientName: {}, page: {}, size: {}, 缓存键: {}, total: {}", 
                        serviceBillId, patientName, page, size, cacheKey, cachedResult.getTotal());
                return cachedResult;
            }

            log.info("分页查询订单信息，serviceBillId: {}, patientName: {}, page: {}, size: {}", 
                    serviceBillId, patientName, page, size);

            // 处理患者姓名参数
            String processedPatientName = (patientName != null && !patientName.trim().isEmpty()) ? patientName.trim() : null;

            // 1. 查询总数
            long total = serviceBillMapper.countServiceBills(serviceBillId, processedPatientName);
            if (total == 0) {
                log.info("未找到符合条件的订单信息");
                PageResult<OrderInfoDto> emptyResult = new PageResult<>(new ArrayList<>(), 0, size, page);
                // 缓存空结果
                unifiedCacheService.cachePageResult(cacheKey, emptyResult);
                return emptyResult;
            }

            // 2. 计算偏移量
            int offset = (page - 1) * size;

            // 3. 分页查询订单主信息
            List<ServiceBill> serviceBills = serviceBillMapper.selectServiceBillsPage(serviceBillId, processedPatientName, offset, size);
            if (serviceBills == null || serviceBills.isEmpty()) {
                log.info("当前页没有数据");
                PageResult<OrderInfoDto> emptyResult = new PageResult<>(new ArrayList<>(), total, size, page);
                // 缓存空结果
                unifiedCacheService.cachePageResult(cacheKey, emptyResult);
                return emptyResult;
            }

            // 4. 构建完整的订单信息（使用批量查询优化）
            List<OrderInfoDto> result = buildOrderInfoListOptimized(serviceBills);

            PageResult<OrderInfoDto> pageResult = new PageResult<>(result, total, size, page);
            
            // 缓存查询结果
            unifiedCacheService.cachePageResult(cacheKey, pageResult);
            
            log.info("分页查询订单信息成功，total: {}, page: {}, size: {}, 返回记录数: {}, 已缓存", 
                    total, page, size, result.size());

            return pageResult;

        } catch (Exception e) {
            log.error("分页查询订单信息失败，serviceBillId: {}, patientName: {}, page: {}, size: {}", 
                    serviceBillId, patientName, page, size, e);
            throw new RuntimeException("分页查询订单信息失败", e);
        }
    }

    /**
     * 第三方标准接口：根据查询请求分页查询订单信息
     *
     * @param request 第三方订单查询请求
     * @return 分页结果
     */
    @Override
    public PageResult<OrderInfoDto> queryOrdersByExternalRequest(ExternalOrderQueryRequest request) {
        try {
            // 参数校验与默认值
            int page = (request.getPage() == null || request.getPage() < 1) ? 1 : request.getPage();
            int size = (request.getSize() == null || request.getSize() < 1) ? 10 : request.getSize();
            if (size > 100) {
                size = 100; // 限制最大每页数量
            }

            ExternalOrderQueryCriteria criteria = new ExternalOrderQueryCriteria();
            criteria.setHospitalId(request.getHospitalId());
            criteria.setServiceBillId(request.getServiceBillId());
            criteria.setPatientName((request.getPatientName() != null && !request.getPatientName().trim().isEmpty())
                    ? request.getPatientName().trim() : null);
            criteria.setStatus(request.getStatus());
            criteria.setSize(size);
            criteria.setOffset((page - 1) * size);

            // 解析时间范围
            if (request.getStartTime() != null && !request.getStartTime().trim().isEmpty()) {
                criteria.setStartTime(LocalDateTime.parse(request.getStartTime().trim(), DateTimeUtils.DATE_TIME_FORMATTER));
            }
            if (request.getEndTime() != null && !request.getEndTime().trim().isEmpty()) {
                criteria.setEndTime(LocalDateTime.parse(request.getEndTime().trim(), DateTimeUtils.DATE_TIME_FORMATTER));
            }

            // 若提供了 hospitalOrderId 且未提供 serviceBillId，则先查对应 serviceBillId 列表
            if (request.getHospitalOrderId() != null && !request.getHospitalOrderId().trim().isEmpty()
                    && request.getServiceBillId() == null) {
                List<Long> ids = hospitalOrderThirdpartyMapper.selectServiceBillIdsByHospitalOrderId(
                        request.getHospitalOrderId().trim());
                if (ids == null || ids.isEmpty()) {
                    log.info("未找到医院订单号 {} 对应的服务单", request.getHospitalOrderId());
                    return new PageResult<>(new ArrayList<>(), 0, size, page);
                }
                criteria.setServiceBillIdsByHospitalOrderId(ids);
            }

            // 查询总数
            long total = serviceBillMapper.countServiceBillsByCriteria(criteria);
            if (total == 0) {
                log.info("第三方标准查询未找到符合条件订单");
                return new PageResult<>(new ArrayList<>(), 0, size, page);
            }

            // 分页查询订单主信息
            List<ServiceBill> serviceBills = serviceBillMapper.selectServiceBillsPageByCriteria(criteria);
            if (serviceBills == null || serviceBills.isEmpty()) {
                return new PageResult<>(new ArrayList<>(), total, size, page);
            }

            // 构建完整订单信息
            List<OrderInfoDto> records = buildOrderInfoListOptimized(serviceBills);

            log.info("第三方标准查询订单成功，total: {}, page: {}, size: {}, 返回记录数: {}",
                    total, page, size, records.size());
            return new PageResult<>(records, total, size, page);

        } catch (Exception e) {
            log.error("第三方标准查询订单失败，request: {}", request, e);
            throw new RuntimeException("查询订单信息失败", e);
        }
    }

    /**
     * 第三方下单推送：接收医院LIS系统推送的订单信息并落库
     * <p>
     * 医院有新病人后，LIS 系统主动推送病人的姓名、条码号（barCode）、标本等信息。
     * 本方法完成：参数校验 → 生成ID → 创建 ServiceBill → 创建 HospitalOrderThirdparty
     * → 创建 ServiceItem → 创建 SampleInfo → 返回成功响应。
     * </p>
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public HospitalOrderPushResponse receiveHospitalOrderPush(HospitalOrderPushRequest request) {
        // 参数基本校验已在 Controller 层通过 @Valid 处理

        // ========== 防重：检查 orderCode 是否已存在 ==========
        HospitalOrderThirdparty existing = hospitalOrderThirdpartyMapper.selectByHospitalOrderId(
                request.getOrderCode().trim());
        if (existing != null) {
            log.info("订单已存在，跳过重复推送: orderCode={}, existingServiceBillId={}",
                    request.getOrderCode(), existing.getServiceBillId());
            return HospitalOrderPushResponse.success("下单成功（已存在）");
        }

        LocalDateTime now = LocalDateTime.now();

        // ========== 1. 生成 serviceBillId ==========
        Long serviceBillId = IdGenerator.nextId();

        // ========== 2. 创建 ServiceBill 订单主表 ==========
        ServiceBill serviceBill = new ServiceBill();
        serviceBill.setServiceBillId(serviceBillId);
        serviceBill.setPatientName(request.getPatientName().trim());

        // 性别转换：男→1，女→2
        Integer sex = parseGender(request.getPatientGender());
        serviceBill.setSex(sex);

        // clinicalInfo = 临床诊断描述（纯文本）
        String diagnosis = (request.getClinicalDiagnosis() != null && !request.getClinicalDiagnosis().trim().isEmpty())
                ? request.getClinicalDiagnosis().trim() : null;
        serviceBill.setClinicalInfo(diagnosis);
        // clinicalInfoData = 临床扩展信息（JSON 串）
        serviceBill.setClinicalInfoData(request.getClinicalExtend());

        // 患者生日
            if (request.getPatientBirthday() != null && !request.getPatientBirthday().trim().isEmpty()) {
            try {
                serviceBill.setTimeBirthday(LocalDateTime.parse(
                        request.getPatientBirthday().trim() + " 00:00:00",
                        DateTimeUtils.DATE_TIME_FORMATTER));
            } catch (Exception e) {
                log.warn("解析患者出生日期失败: {}", request.getPatientBirthday());
            }
        }

        serviceBill.setStatus(1); // 1-已通过，可实验
        serviceBill.setHospitalId(request.getOrderCode().trim());
        serviceBill.setPatientId(request.getPatientId() != null ? request.getPatientId().trim() : null);
        serviceBill.setLabName(null);
        serviceBill.setLabCode(null);

        serviceBill.setLimsTestCode(request.getLisProduct().trim());
        serviceBill.setCreatedAt(now);
        serviceBill.setUpdatedAt(now);
        serviceBillMapper.insertServiceBill(serviceBill);
        log.info("第三方下单推送：ServiceBill 创建成功，serviceBillId={}", serviceBillId);

        // ========== 3. 创建 HospitalOrderThirdparty 院内信息表 ==========
        HospitalOrderThirdparty thirdparty = new HospitalOrderThirdparty();
            thirdparty.setServiceBillId(serviceBillId);
        thirdparty.setHospitalOrderId(request.getOrderCode().trim());
        thirdparty.setPatientSex(sex);
        thirdparty.setPatientAge(request.getPatientAge());
        thirdparty.setPatientArea(request.getWard());
        thirdparty.setOrderType(request.getOrderType());
        if (request.getOrderType() != null && request.getOrderType() == 1) {
            thirdparty.setCardCode(request.getClinicNo());
            thirdparty.setHospitalNum(null);
        } else {
            thirdparty.setHospitalNum(request.getClinicNo());
            thirdparty.setCardCode(null);
        }
        thirdparty.setOfficeName(request.getDepartment());
        thirdparty.setDoctor(request.getDoctor().trim());
        thirdparty.setBedNum(request.getBedNo());
        thirdparty.setSampleId(request.getBarCode());
        thirdparty.setSampleType(null);
        thirdparty.setSampleTime(null);
        thirdparty.setReceiveTime(now);
        if (request.getOrderCreateTime() != null && !request.getOrderCreateTime().trim().isEmpty()) {
            try {
                thirdparty.setCreatedAt(LocalDateTime.parse(
                        request.getOrderCreateTime().trim(),
                        DateTimeUtils.DATE_TIME_FORMATTER));
            } catch (Exception e) {
                log.warn("解析下单时间（院方）失败: {}", request.getOrderCreateTime());
            }
        }
        hospitalOrderThirdpartyMapper.insertHospitalOrderThirdparty(thirdparty);
        log.info("第三方下单推送：HospitalOrderThirdparty 创建成功，serviceBillId={}", serviceBillId);

        // ========== 4. 创建 ServiceItem 检测项目 + SampleInfo 样本 ==========
        ServiceItem serviceItem = new ServiceItem();
        serviceItem.setServiceBillId(serviceBillId);
        serviceItem.setLimsTestCode(request.getLisProduct().trim());
        serviceItem.setCreatedAt(now);
        serviceItemMapper.insertServiceItem(serviceItem);
        Long itemId = serviceItem.getItemId();
        log.info("第三方下单推送：ServiceItem 创建成功，itemId={}, serviceBillId={}", itemId, serviceBillId);

        List<SampleInfo> sampleInfoList = new ArrayList<>();

        for (HospitalOrderPushRequest.SampleItem sampleItem : request.getSampleList()) {
            if (sampleItem.getSampleCode() == null || sampleItem.getSampleCode().trim().isEmpty()) {
                log.warn("样本编码为空，跳过该样本: {}", sampleItem);
                continue;
            }

            SampleInfo sampleInfo = new SampleInfo();
            sampleInfo.setItemId(itemId);
            sampleInfo.setSamplerCode(sampleItem.getSampleCode().trim());
            sampleInfo.setSamplePurpose(true);
            sampleInfo.setStopBindSampleCode(0);
            sampleInfo.setSubmissionCount(0);
            sampleInfo.setConfirmed(0);

            if (sampleItem.getSamplingTime() != null && !sampleItem.getSamplingTime().trim().isEmpty()) {
                try {
                    sampleInfo.setTimeSampling(LocalDateTime.parse(
                            sampleItem.getSamplingTime().trim(), DateTimeUtils.DATE_TIME_FORMATTER));
                } catch (Exception e) {
                    log.warn("解析采样时间失败: {}", sampleItem.getSamplingTime());
                }
            }

            if (sampleItem.getSampleReceiveTime() != null && !sampleItem.getSampleReceiveTime().trim().isEmpty()) {
                try {
                    sampleInfo.setSampleReceiveTime(LocalDateTime.parse(
                            sampleItem.getSampleReceiveTime().trim(), DateTimeUtils.DATE_TIME_FORMATTER));
                } catch (Exception e) {
                    log.warn("解析样本接收时间失败: {}", sampleItem.getSampleReceiveTime());
                }
            }

            sampleInfo.setSampleTypeName(sampleItem.getSampleType().trim());
            sampleInfo.setHistologicOrigin(sampleItem.getSampleAcquireOrigin());
            sampleInfo.setCreatedAt(now);
            sampleInfoList.add(sampleInfo);
        }

        if (!sampleInfoList.isEmpty()) {
            sampleInfoMapper.insertBatchSampleInfos(sampleInfoList);
            log.info("第三方下单推送：Batch 插入 {} 个样本信息，serviceBillId={}", sampleInfoList.size(), serviceBillId);
        }

        log.info("第三方下单推送成功: orderCode={}, serviceBillId={}",
                request.getOrderCode(), serviceBillId);
        return HospitalOrderPushResponse.success();


    }

    /** 将"男"/"女"转为 1/2；未知/null 返回 null */
    private Integer parseGender(String gender) {
        if (gender == null) return null;
        String trimmed = gender.trim();
        if ("男".equals(trimmed)) return 1;
        if ("女".equals(trimmed)) return 2;
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 查询全部订单信息（使用批量优化）
     *
     * @return 订单信息列表
     */
    private List<OrderInfoDto> queryAllOrderInfo() {
        try {
            // 1. 查询所有订单主信息
            List<ServiceBill> serviceBills = serviceBillMapper.selectAllServiceBills();
            if (serviceBills == null || serviceBills.isEmpty()) {
                log.info("未找到任何订单信息");
                return new ArrayList<>();
            }

            // 2. 使用批量优化方法构建订单信息
            List<OrderInfoDto> result = buildOrderInfoListOptimized(serviceBills);

            log.info("查询全部订单信息成功，返回记录数: {}", result.size());
            return result;

        } catch (Exception e) {
            log.error("查询全部订单信息异常", e);
            throw new RuntimeException("查询全部订单信息失败", e);
        }
    }

    /**
     * 根据ID查询指定订单信息（使用批量优化）
     *
     * @param serviceBillId 服务单ID
     * @return 订单信息列表
     */
    private List<OrderInfoDto> queryOrderInfoById(Long serviceBillId) {
        try {
            // 1. 查询订单主信息
            ServiceBill serviceBill = serviceBillMapper.selectByServiceBillId(serviceBillId);
            if (serviceBill == null) {
                log.warn("未找到服务单信息，serviceBillId: {}", serviceBillId);
                return new ArrayList<>();
            }

            // 2. 将单个订单放入列表并使用批量优化方法构建
            List<ServiceBill> serviceBills = new ArrayList<>();
            serviceBills.add(serviceBill);
            List<OrderInfoDto> result = buildOrderInfoListOptimized(serviceBills);

            log.info("查询指定订单信息成功，serviceBillId: {}, 返回记录数: {}", serviceBillId, result.size());
            return result;

        } catch (Exception e) {
            log.error("查询指定订单信息异常，serviceBillId: {}", serviceBillId, e);
            throw new RuntimeException("查询订单信息失败", e);
        }
    }

    /**
     * 根据患者姓名查询订单信息（使用批量优化）
     *
     * @param patientName 患者姓名
     * @return 订单信息列表
     */
    private List<OrderInfoDto> queryOrderInfoByPatientName(String patientName) {
        try {
            // 1. 根据患者姓名查询订单主信息
            List<ServiceBill> serviceBills = serviceBillMapper.selectByPatientName(patientName);
            if (serviceBills == null || serviceBills.isEmpty()) {
                log.info("未找到患者姓名为 {} 的订单信息", patientName);
                return new ArrayList<>();
            }

            // 2. 使用批量优化方法构建订单信息
            List<OrderInfoDto> result = buildOrderInfoListOptimized(serviceBills);

            log.info("根据患者姓名查询订单信息成功，patientName: {}, 返回记录数: {}", patientName, result.size());
            return result;

        } catch (Exception e) {
            log.error("根据患者姓名查询订单信息异常，patientName: {}", patientName, e);
            throw new RuntimeException("根据患者姓名查询订单信息失败", e);
        }
    }


    /**
     * 将LocalDateTime转换为字符串
     */
    private String formatDateTime(LocalDateTime dateTime) {
        return DateTimeUtils.format(dateTime);
    }

    /**
     * 计算年龄 - 使用AgeUtils工具类
     */
    private String calculateAge(HospitalOrderThirdparty hospitalInfo, ServiceBill serviceBill) {
        return AgeUtils.calculateAge(serviceBill.getTimeBirthday());
    }

    /**
     * 批量优化的订单信息构建方法 - 解决N+1查询问题
     * 
     * @param serviceBills 服务单列表
     * @return 订单信息DTO列表
     */
    private List<OrderInfoDto> buildOrderInfoListOptimized(List<ServiceBill> serviceBills) {
        if (serviceBills == null || serviceBills.isEmpty()) {
            return new ArrayList<>();
        }

        try {
            // 1. 收集所有serviceBillId
            List<Long> serviceBillIds = serviceBills.stream()
                    .map(ServiceBill::getServiceBillId)
                    .collect(Collectors.toList());

            // 2. 批量查询所有相关数据
            List<ServiceItem> allServiceItems = serviceItemMapper.selectByServiceBillIds(serviceBillIds);
            List<ExpFields> allExpFields = expFieldsMapper.selectByServiceBillIds(serviceBillIds);
            List<HospitalOrderThirdparty> allHospitalInfos = hospitalOrderThirdpartyMapper.selectByServiceBillIds(serviceBillIds);

            // 3. 收集所有itemId并批量查询样本信息
            List<Long> itemIds = allServiceItems.stream()
                    .map(ServiceItem::getItemId)
                    .collect(Collectors.toList());
            List<SampleInfo> allSampleInfos = itemIds.isEmpty() ? new ArrayList<>() : sampleInfoMapper.selectByItemIds(itemIds);

            // 4. 构建索引映射以提高查找效率
            Map<Long, List<ServiceItem>> serviceItemsMap = allServiceItems.stream()
                    .collect(Collectors.groupingBy(ServiceItem::getServiceBillId));

            Map<Long, ExpFields> expFieldsMap = allExpFields.stream()
                    .collect(Collectors.toMap(ExpFields::getServiceBillId, Function.identity(), (existing, replacement) -> existing));

            Map<Long, HospitalOrderThirdparty> hospitalInfoMap = allHospitalInfos.stream()
                    .collect(Collectors.toMap(HospitalOrderThirdparty::getServiceBillId, Function.identity(), (existing, replacement) -> existing));

            Map<Long, List<SampleInfo>> sampleInfoMap = allSampleInfos.stream()
                    .collect(Collectors.groupingBy(SampleInfo::getItemId));

            // 5. 构建结果列表
            List<OrderInfoDto> result = new ArrayList<>();
            for (ServiceBill serviceBill : serviceBills) {
                Long serviceBillId = serviceBill.getServiceBillId();
                
                // 获取对应的数据
                List<ServiceItem> serviceItems = serviceItemsMap.getOrDefault(serviceBillId, new ArrayList<>());
                ExpFields expFields = expFieldsMap.get(serviceBillId);
                HospitalOrderThirdparty hospitalInfo = hospitalInfoMap.get(serviceBillId);

                // 构建订单信息DTO（使用优化版本）
                OrderInfoDto orderInfoDto = buildOrderInfoDtoOptimized(serviceBill, serviceItems, expFields, hospitalInfo, sampleInfoMap);
                result.add(orderInfoDto);
            }

            log.info("批量构建订单信息成功，处理订单数: {}", serviceBills.size());
            return result;

        } catch (Exception e) {
            log.error("批量构建订单信息失败", e);
            throw new RuntimeException("批量构建订单信息失败", e);
        }
    }

    /**
     * 优化版本的订单信息DTO构建 - 使用预加载的样本信息映射
     */
    private OrderInfoDto buildOrderInfoDtoOptimized(ServiceBill serviceBill, List<ServiceItem> serviceItems, 
                                                   ExpFields expFields, HospitalOrderThirdparty hospitalInfo,
                                                   Map<Long, List<SampleInfo>> sampleInfoMap) {
        if (serviceBill == null) {
            log.warn("ServiceBill不能为空");
            return new OrderInfoDto();
        }

        OrderInfoDto dto = new OrderInfoDto();

        // 设置基本信息
        dto.setServiceBillId(serviceBill.getServiceBillId());
        dto.setPatientName(serviceBill.getPatientName());
        dto.setSex(serviceBill.getSex());
        dto.setClinicalInfo(serviceBill.getClinicalInfo());
        dto.setClinicalInfoData(serviceBill.getClinicalInfoData());
        dto.setTimeBirthday(formatDateTime(serviceBill.getTimeBirthday()));
        dto.setStatus(serviceBill.getStatus());
        dto.setHospitalId(serviceBill.getHospitalId());
        dto.setPatientId(serviceBill.getPatientId());
        dto.setLabName(serviceBill.getLabName());
        dto.setLabCode(serviceBill.getLabCode());
        dto.setAssociationServiceBillIds(serviceBill.getAssociationServiceBillIds());
        dto.setCreatedAt(formatDateTime(serviceBill.getCreatedAt()));
        dto.setUpdatedAt(formatDateTime(serviceBill.getUpdatedAt()));

        // 设置检测项目列表
        if (serviceItems != null && !serviceItems.isEmpty()) {
            List<YoaiOrderDetailResponse.ServiceItemDto> serviceItemDtos = new ArrayList<>();
            for (ServiceItem item : serviceItems) {
                YoaiOrderDetailResponse.ServiceItemDto serviceItemDto = new YoaiOrderDetailResponse.ServiceItemDto();
                serviceItemDto.setLimsTestCode(item.getLimsTestCode());

                // 从预加载的映射中获取样本信息
                List<SampleInfo> sampleInfos = sampleInfoMap.getOrDefault(item.getItemId(), new ArrayList<>());
                if (!sampleInfos.isEmpty()) {
                    List<YoaiOrderDetailResponse.SamplerInfoDto> samplerInfoDtos = new ArrayList<>();
                    for (SampleInfo sampleInfo : sampleInfos) {
                        YoaiOrderDetailResponse.SamplerInfoDto samplerInfoDto = new YoaiOrderDetailResponse.SamplerInfoDto();
                        samplerInfoDto.setSamplerCode(sampleInfo.getSamplerCode());
                        samplerInfoDto.setSamplePurpose(sampleInfo.getSamplePurpose());
                        samplerInfoDto.setStopBindSampleCode(sampleInfo.getStopBindSampleCode());
                        samplerInfoDto.setSamplingType(sampleInfo.getSamplingType());
                        samplerInfoDto.setHistologicOrigin(sampleInfo.getHistologicOrigin());
                        samplerInfoDto.setTimeSampling(formatDateTime(sampleInfo.getTimeSampling()));
                        samplerInfoDto.setSampleReceiveTime(formatDateTime(sampleInfo.getSampleReceiveTime()));
                        samplerInfoDto.setSampleTypeName(sampleInfo.getSampleTypeName());
                        samplerInfoDto.setIdentityCode(sampleInfo.getIdentityCode());
                        samplerInfoDto.setIdentityDesc(sampleInfo.getIdentityDesc());
                        samplerInfoDto.setIdentityName(sampleInfo.getIdentityName());
                        samplerInfoDto.setConfirmed(sampleInfo.getConfirmed());
                        samplerInfoDto.setSubmissionCount(sampleInfo.getSubmissionCount());
                        samplerInfoDto.setReportTime(formatDateTime(sampleInfo.getReportTime()));
                        samplerInfoDtos.add(samplerInfoDto);
                    }
                    serviceItemDto.setSamplerInfoList(samplerInfoDtos);
                } else {
                    serviceItemDto.setSamplerInfoList(new ArrayList<>());
                }
                // set per-item sample counts and submitted counts (based on submissionCount)
                try {
                    int itemTotal = 0;
                    int itemSubmitted = 0;
                    for (SampleInfo s : sampleInfos) {
                        if (s.getSamplePurpose() != null && s.getSamplePurpose()) {
                            itemTotal++;
                            if (s.getSubmissionCount() != null && s.getSubmissionCount() > 0) {
                                itemSubmitted++;
                            }
                        }
                    }
                    serviceItemDto.setSampleCount(itemTotal);
                    serviceItemDto.setSubmittedCount(itemSubmitted);
                    // 如果所有实验样本都已提交，设置状态为3（已完成），否则为0
                    serviceItemDto.setStatus(itemTotal > 0 && itemSubmitted >= itemTotal ? 3 : 0);
                } catch (Exception ex) {
                    serviceItemDto.setSampleCount(sampleInfos.size());
                    serviceItemDto.setSubmittedCount(0);
                    serviceItemDto.setStatus(0);
                }
                serviceItemDtos.add(serviceItemDto);
            }
            dto.setServiceItemList(serviceItemDtos);
        } else {
            dto.setServiceItemList(new ArrayList<>());
        }

        // 6. 计算该订单的实验样本总数与已提交数量（基于 submissionCount），并获取最新的报告时间
        try {
            int total = 0;
            int submitted = 0;
            LocalDateTime latestReportTime = null;
            if (serviceItems != null && !serviceItems.isEmpty()) {
                for (ServiceItem item : serviceItems) {
                    List<SampleInfo> sampleInfos = sampleInfoMap.getOrDefault(item.getItemId(), new ArrayList<>());
                    for (SampleInfo s : sampleInfos) {
                        if (s.getSamplePurpose() != null && s.getSamplePurpose()) {
                            total++;
                            if (s.getSubmissionCount() != null && s.getSubmissionCount() > 0) {
                                submitted++;
                                // 获取最新的报告时间
                                if (s.getReportTime() != null) {
                                    if (latestReportTime == null || s.getReportTime().isAfter(latestReportTime)) {
                                        latestReportTime = s.getReportTime();
                                    }
                                }
                            }
                        }
                    }
                }
            }
            dto.setSubmittedCount(submitted);
            dto.setTotalSamples(total);
            dto.setReportTime(formatDateTime(latestReportTime));
        } catch (Exception ex) {
            log.warn("计算订单提交统计失败，serviceBillId={}, error={}", serviceBill.getServiceBillId(), ex.getMessage());
            dto.setSubmittedCount(0);
            dto.setTotalSamples(0);
            dto.setReportTime(null);
        }

        // 设置扩展字段信息
        if (expFields != null) {
            YoaiOrderDetailResponse.ExpFieldsDto expFieldsDto = new YoaiOrderDetailResponse.ExpFieldsDto();
            expFieldsDto.setDoctorName(expFields.getDoctorName());
            expFieldsDto.setDepartmentName(expFields.getDepartmentName());
            expFieldsDto.setIsGift(expFields.getIsGift());
            dto.setExpFileds(expFieldsDto);
        }

        // 设置院内信息
        if (hospitalInfo != null) {
            dto.setHospitalOrderId(hospitalInfo.getHospitalOrderId());
            // 智能计算年龄：如果已填写则使用，未填写则通过出生日期计算
            dto.setPatientAge(calculateAge(hospitalInfo, serviceBill));
            dto.setPatientArea(hospitalInfo.getPatientArea());
            dto.setOrderType(hospitalInfo.getOrderType());
            dto.setHospitalNum(hospitalInfo.getHospitalNum());
            dto.setCardCode(hospitalInfo.getCardCode());
            dto.setOfficeName(hospitalInfo.getOfficeName());
            dto.setDoctor(hospitalInfo.getDoctor());
            dto.setBedNum(hospitalInfo.getBedNum());
            dto.setSampleId(hospitalInfo.getSampleId());
            dto.setSampleType(hospitalInfo.getSampleType());
            dto.setSampleTime(formatDateTime(hospitalInfo.getSampleTime()));
            dto.setReceiveTime(formatDateTime(hospitalInfo.getReceiveTime()));
        }

        return dto;
    }

    /**
     * 数据更新后清除相关缓存
     * 当订单信息发生变更时调用此方法清除相关缓存
     * 
     * @param serviceBillId 服务单ID
     */
    public void evictOrderCachesAfterUpdate(Long serviceBillId) {
        try {
            log.info("开始清除订单缓存，serviceBillId: {}", serviceBillId);
            
            // 🔥 使用统一缓存服务清除该订单的所有相关缓存
            if (serviceBillId != null) {
                unifiedCacheService.evictOrderRelatedCaches(serviceBillId);
            }
            
            // 强制清除所有分页缓存，确保分页数据完全同步
            unifiedCacheService.evictAllPageCaches();
            
            log.info("清除订单缓存完成，serviceBillId: {}，使用统一缓存服务", serviceBillId);
            
        } catch (Exception e) {
            log.error("清除订单缓存失败，serviceBillId: {}", serviceBillId, e);
        }
    }
    
    /**
     * 患者信息更新后清除相关缓存
     * 当患者姓名发生变更时调用此方法清除相关缓存
     * 
     * @param patientName 患者姓名
     */
    public void evictPatientCachesAfterUpdate(String patientName) {
        try {
            log.info("开始清除患者缓存，patientName: {}", patientName);
            
            // 🔥 使用统一缓存服务清除该患者的所有相关缓存
            if (patientName != null && !patientName.trim().isEmpty()) {
                unifiedCacheService.evictPatientRelatedCaches(patientName);
            }
            
            // 强制清除所有分页缓存，确保患者数据变更后分页完全同步
            unifiedCacheService.evictAllPageCaches();
            
            log.info("清除患者缓存完成，patientName: {}，使用统一缓存服务", patientName);
            
        } catch (Exception e) {
            log.error("清除患者缓存失败，patientName: {}", patientName, e);
        }
    }
    
    /**
     * 批量数据更新后清除所有订单缓存
     * 当进行批量操作或不确定影响范围时调用此方法
     */
    public void evictAllOrderCachesAfterBatchUpdate() {
        try {
            log.info("开始清除所有订单缓存（批量更新后）");
            
            // 🔥 使用统一缓存服务清除所有相关缓存
            unifiedCacheService.evictAllRelatedCaches();
            
            log.info("清除所有订单缓存完成（批量更新后），使用统一缓存服务");
            
        } catch (Exception e) {
            log.error("清除所有订单缓存失败（批量更新后）", e);
        }
    }
    
    /**
     * 预热缓存 - 预加载常用查询的缓存
     * 可以在系统启动或空闲时调用以提升用户体验
     */
    public void warmUpCache() {
        try {
            log.info("开始预热订单信息缓存");
            
            // 预热全量查询缓存
            orderInfoList(null, null);
            
            log.info("订单信息缓存预热完成");
            
        } catch (Exception e) {
            log.error("订单信息缓存预热失败", e);
        }
    }
}

