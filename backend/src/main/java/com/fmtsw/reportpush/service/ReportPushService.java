package com.fmtsw.reportpush.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmtsw.config.ReportPushProperties;
import com.fmtsw.config.ReportPushS3Properties;
import com.fmtsw.dto.PageResult;
import com.fmtsw.exception.BusinessException;
import com.fmtsw.reportpush.dto.BatchItemResult;
import com.fmtsw.reportpush.dto.IndexStatusDto;
import com.fmtsw.reportpush.dto.OrderQuery;
import com.fmtsw.reportpush.dto.OrderRowDto;
import com.fmtsw.reportpush.entity.ReportFileIndex;
import com.fmtsw.reportpush.entity.ReportHospital;
import com.fmtsw.reportpush.entity.ReportPushRecord;
import com.fmtsw.reportpush.entity.ReportUserOrg;
import com.fmtsw.reportpush.mapper.ReportFileIndexMapper;
import com.fmtsw.reportpush.mapper.ReportHospitalMapper;
import com.fmtsw.reportpush.mapper.ReportPushRecordMapper;
import com.fmtsw.reportpush.mapper.ReportUserOrgMapper;
import com.fmtsw.reportpush.ordermapper.OrderMapper;
import com.fmtsw.security.SecurityUtils;
import com.fmtsw.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 报告推送核心业务
 * <p>
 * 流程：读取本地订单库（只读）→ 扫描报告目录建索引 → 采样编码+姓名双重校验智能匹配 →
 * 操作员确认 → 上传 RustFS（公开读 URL）→ 调用医院推送接口 → 更新推送状态。
 * </p>
 * <p>
 * 数据隔离：销售角色只能看到绑定机构（report_user_org）的订单；生信/超管不受限。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportPushService {

    public static final int STATUS_NOT_UPLOADED = 0;
    public static final int STATUS_UPLOADED = 1;
    public static final int STATUS_PUSH_SUCCESS = 2;
    public static final int STATUS_PUSH_FAILED = 3;

    private final OrderMapper orderMapper;
    private final ReportPushRecordMapper recordMapper;
    private final ReportUserOrgMapper userOrgMapper;
    private final ReportHospitalMapper hospitalMapper;
    private final ReportFileIndexMapper reportFileIndexMapper;
    private final ReportFileIndexService fileIndexService;
    private final S3Client reportPushS3Client;
    private final ReportPushS3Properties s3Properties;
    private final ReportPushProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter YEAR_MONTH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 数据隔离 ====================

    /**
     * 当前登录用户是否为销售角色（只能看绑定机构的订单）
     */
    private boolean isSales() {
        UserPrincipal principal = SecurityUtils.getCurrentUser();
        if (principal == null) {
            return false;
        }
        return principal.getRoles().stream()
                .anyMatch(r -> r.getCode() != null && r.getCode().toUpperCase().endsWith("SALES"));
    }

    /**
     * 当前销售用户绑定的机构列表
     */
    private List<String> currentUserAgentScope() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return List.of();
        }
        return userOrgMapper.findByUserId(userId).stream()
                .map(ReportUserOrg::getAgentName)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    // ==================== 下拉数据 ====================

    /**
     * 机构列表（销售仅返回绑定机构；生信/超管返回全部）
     */
    public List<String> listAgents() {
        if (isSales()) {
            return currentUserAgentScope();
        }
        return orderMapper.listAgents();
    }

    /**
     * 销售列表（可按机构过滤）
     */
    public List<String> listSellers(String agentName) {
        return orderMapper.listSellers(agentName);
    }

    // ==================== 订单列表 ====================

    /**
     * 条件分页查询订单，回填推送状态与本地报告文件检测结果
     */
    public PageResult<OrderRowDto> listOrders(OrderQuery query) {
        int page = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int size = query.getSize() == null || query.getSize() < 1 ? 20 : Math.min(query.getSize(), 200);
        query.setPage(page);
        query.setSize(size);

        if (isSales()) {
            List<String> scope = currentUserAgentScope();
            if (scope.isEmpty()) {
                // 销售未绑定任何机构：直接返回空
                return new PageResult<>(List.of(), 0, size, page);
            }
            query.setAgentList(scope);
        }

        // 状态筛选：状态记录在 db_report_bridge，与订单库跨库，先取采样编码再回落到订单查询
        if (query.getStatus() != null) {
            if (query.getStatus() == STATUS_NOT_UPLOADED) {
                List<String> allUploaded = recordMapper.findAllSampleCodes();
                if (!allUploaded.isEmpty()) {
                    query.setExcludedSampleCodeList(allUploaded);
                }
            } else {
                List<String> codes = recordMapper.findSampleCodesByStatus(query.getStatus());
                if (codes.isEmpty()) {
                    return new PageResult<>(List.of(), 0, size, page);
                }
                query.setSampleCodeList(codes);
            }
        }

        long total = orderMapper.countOrders(query);
        query.setOffset((page - 1) * size);
        List<OrderRowDto> rows = orderMapper.queryOrders(query);

        fillPushRecords(rows);
        detectLocalFiles(rows);
        matchLocalFiles(rows);
        fillHospitalIds(rows);

        return new PageResult<>(rows, total, size, page);
    }

    /**
     * 回填医院编号（report_hospital 映射）
     */
    private void fillHospitalIds(List<OrderRowDto> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<String> agents = rows.stream()
                .map(OrderRowDto::getAgentName)
                .filter(StringUtils::hasText)
                .distinct()
                .collect(Collectors.toList());
        if (agents.isEmpty()) {
            return;
        }
        Map<String, ReportHospital> map = hospitalMapper.findByAgentNames(agents).stream()
                .collect(Collectors.toMap(ReportHospital::getAgentName, h -> h, (a, b) -> a));
        for (OrderRowDto row : rows) {
            ReportHospital hospital = map.get(row.getAgentName());
            row.setHospitalId(hospital != null ? hospital.getHospitalId() : null);
        }
    }

    /**
     * 回填推送记录状态
     */
    private void fillPushRecords(List<OrderRowDto> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<String> codes = rows.stream().map(OrderRowDto::getSampleCode).collect(Collectors.toList());
        Map<String, ReportPushRecord> recMap = recordMapper.findBySampleCodes(codes).stream()
                .collect(Collectors.toMap(ReportPushRecord::getSampleCode, r -> r, (a, b) -> a));
        for (OrderRowDto row : rows) {
            ReportPushRecord rec = recMap.get(row.getSampleCode());
            if (rec != null) {
                applyRecord(row, rec);
            } else {
                row.setPushStatus(STATUS_NOT_UPLOADED);
            }
        }
    }

    /**
     * 本地报告文件检测：按（销售,机构）分组，一次目录扫描回填整组
     */
    private void detectLocalFiles(List<OrderRowDto> rows) {
        Map<String, List<OrderRowDto>> groups = new LinkedHashMap<>();
        for (OrderRowDto row : rows) {
            if (!StringUtils.hasText(row.getSellerName()) || !StringUtils.hasText(row.getAgentName())) {
                row.setDetectedFiles(List.of());
                row.setDetectedCount(0);
                continue;
            }
            groups.computeIfAbsent(row.getSellerName() + "\u0001" + row.getAgentName(), k -> new ArrayList<>()).add(row);
        }
        for (Map.Entry<String, List<OrderRowDto>> entry : groups.entrySet()) {
            String[] sellerAgent = entry.getKey().split("\u0001", -1);
            List<String> pdfs = listPdfFiles(resolveReportDir(sellerAgent[0], sellerAgent[1]));
            for (OrderRowDto row : entry.getValue()) {
                row.setDetectedFiles(pdfs);
                row.setDetectedCount(pdfs.size());
            }
        }
    }

    /**
     * 索引匹配回填：Agent 上报表（report_file_index）优先 + 本地扫描索引兜底，
     * 为每个订单按「采样编码 + 姓名」双重校验匹配报告文件
     */
    private void matchLocalFiles(List<OrderRowDto> rows) {
        boolean dataReady = fileIndexService.isDataReady();
        for (OrderRowDto row : rows) {
            ReportFileIndexService.MatchResult m = fileIndexService.match(
                    row.getSampleCode(), row.getPatientName(), row.getAgentName());
            row.setIndexReady(dataReady);
            row.setMatchedFile(m.getMatchedFile());
            row.setMatchMethod(m.getMatchMethod());
            row.setMatchedFiles(m.getMatchedFiles());
        }
    }

    // ==================== 报告文件扫描 / 索引状态 ====================

    /**
     * 全量扫描报告根目录并重建索引（返回索引状态）
     */
    public IndexStatusDto scanReports() {
        return fileIndexService.scan();
    }

    /**
     * 当前索引状态（不触发扫描）
     */
    public IndexStatusDto indexStatus() {
        return fileIndexService.status();
    }

    // ==================== 确认上传 ====================

    /**
     * 确认上传：智能匹配或指定服务器上的报告 PDF → 上传 RustFS → 记录状态为「已上传」
     *
     * @param sampleCode 采样编码
     * @param fileName   报告文件名；不传时优先用索引智能匹配（采样编码+姓名），
     *                   未命中再退回旧约定目录 {销售}/{机构} 下的唯一 PDF
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderRowDto confirmUpload(String sampleCode, String fileName) {
        OrderRowDto order = requireOrder(sampleCode);
        // 医院编号（桶内目录分类）；未分配编号的机构不允许上传
        ReportHospital hospital = hospitalMapper.findByAgentName(order.getAgentName());
        if (hospital == null || !StringUtils.hasText(hospital.getHospitalId())) {
            throw BusinessException.validationError("该机构尚未分配医院编号，请先在「医院编号管理」中维护（agent=" + order.getAgentName() + "）");
        }
        Path dir = resolveReportDir(order.getSellerName(), order.getAgentName());
        List<String> pdfs = listPdfFiles(dir);

        String target;
        Path file;
        if (StringUtils.hasText(fileName)) {
            // 显式指定文件名：Agent 上报表优先（定位已上传对象，直接登记），否则退回本地索引/旧目录
            ReportFileIndex agentHit = reportFileIndexMapper.findByFileName(fileName);
            if (agentHit != null && StringUtils.hasText(agentHit.getObjectKey())) {
                return registerAgentUploaded(order, agentHit);
            }
            ReportFileIndexService.IndexedFile hit = fileIndexService.findByFileName(fileName);
            if (hit != null) {
                file = Path.of(hit.getFilePath());
                target = fileName;
            } else {
                if (!pdfs.contains(fileName)) {
                    throw BusinessException.validationError("报告目录中不存在该文件：" + fileName);
                }
                file = dir.resolve(fileName);
                target = fileName;
            }
        } else {
            // 未指定文件名：Agent 已上传到 RustFS 则直接登记（服务只读 RustFS，不访问本地目录）
            ReportFileIndex agentHit = reportFileIndexMapper.findBySampleCode(sampleCode);
            if (agentHit != null && StringUtils.hasText(agentHit.getObjectKey())) {
                return registerAgentUploaded(order, agentHit);
            }
            // 否则用索引智能匹配（采样编码+姓名双重校验）
            ReportFileIndexService.MatchResult m = fileIndexService.match(sampleCode, order.getPatientName(), order.getAgentName());
            // Agent 姓名命中（sampleCode 未绑定但姓名+机构命中上报表）→ 直接登记，无需读本地文件
            if (m.getAgentRecord() != null && StringUtils.hasText(m.getAgentRecord().getObjectKey())) {
                return registerAgentUploaded(order, m.getAgentRecord());
            }
            List<String> matched = m.getMatchedFiles() == null ? List.of() : m.getMatchedFiles();
            if (matched.size() == 1 && StringUtils.hasText(m.getMatchedFilePath())) {
                // 本地索引命中（本地文件路径，可直接读取上传）
                file = Path.of(m.getMatchedFilePath());
                target = m.getMatchedFile();
            } else if (matched.size() > 1) {
                throw BusinessException.validationError("智能匹配到多个报告文件，请指定文件名：" + matched);
            } else {
                // 索引未命中：退回旧逻辑，{销售}/{机构} 目录下唯一 PDF
                if (pdfs.isEmpty()) {
                    throw BusinessException.validationError("未匹配到报告文件，且报告目录中也未找到 PDF：" + dir);
                }
                if (pdfs.size() > 1) {
                    throw BusinessException.validationError("报告目录下存在多个 PDF，请指定文件名：" + pdfs);
                }
                target = pdfs.get(0);
                file = dir.resolve(target);
            }
        }

        String objectKey = buildObjectKey(hospital.getHospitalId(), order.getSampleCode(), target);
        try (InputStream in = Files.newInputStream(file)) {
            reportPushS3Client.putObject(PutObjectRequest.builder()
                            .bucket(s3Properties.getBucketName())
                            .key(objectKey)
                            .contentType("application/pdf")
                            .build(),
                    RequestBody.fromInputStream(in, Files.size(file)));
            log.info("ReportPush 报告上传成功：bucket={} key={} size={} sampleCode={}",
                    s3Properties.getBucketName(), objectKey, Files.size(file), sampleCode);
        } catch (IOException e) {
            log.error("报告文件读取失败：sampleCode={} file={}", sampleCode, file, e);
            throw new BusinessException("报告文件读取失败：" + target, "FILE_IO_ERROR");
        }

        ReportPushRecord rec = recordMapper.findBySampleCode(sampleCode);
        if (rec == null) {
            rec = new ReportPushRecord();
            rec.setSampleCode(sampleCode);
        }
        rec.setPatientName(order.getPatientName());
        rec.setMobile(isPhoneLike(order.getContactInfo()) ? order.getContactInfo() : null);
        rec.setAgentName(order.getAgentName());
        rec.setSellerName(order.getSellerName());
        rec.setFileObjectKey(objectKey);
        rec.setFileUrl(buildPublicUrl(objectKey));
        rec.setFileName(target);
        rec.setFileSize(safeSize(file));
        rec.setPushStatus(STATUS_UPLOADED);
        rec.setUploadedAt(LocalDateTime.now());
        rec.setPushTime(null);
        rec.setFailReason(null);
        recordMapper.upsert(rec);

        OrderRowDto row = new OrderRowDto();
        copyOrderFields(order, row);
        applyRecord(row, rec);
        row.setDetectedFiles(pdfs);
        row.setDetectedCount(pdfs.size());
        return row;
    }

    /**
     * 登记 Agent 已上传到 RustFS 的报告：直接落推送记录（状态=已上传），不再读本地文件
     */
    private OrderRowDto registerAgentUploaded(OrderRowDto order, ReportFileIndex idx) {
        ReportPushRecord rec = recordMapper.findBySampleCode(order.getSampleCode());
        if (rec == null) {
            rec = new ReportPushRecord();
            rec.setSampleCode(order.getSampleCode());
        }
        rec.setPatientName(StringUtils.hasText(idx.getPatientName()) ? idx.getPatientName() : order.getPatientName());
        rec.setMobile(isPhoneLike(order.getContactInfo()) ? order.getContactInfo() : null);
        rec.setAgentName(StringUtils.hasText(idx.getAgentName()) ? idx.getAgentName() : order.getAgentName());
        rec.setSellerName(StringUtils.hasText(idx.getSellerName()) ? idx.getSellerName() : order.getSellerName());
        rec.setFileObjectKey(idx.getObjectKey());
        rec.setFileUrl(StringUtils.hasText(idx.getFileUrl()) ? idx.getFileUrl() : buildPublicUrl(idx.getObjectKey()));
        rec.setFileName(idx.getFileName());
        rec.setFileSize(idx.getFileSize() != null ? idx.getFileSize() : 0L);
        rec.setPushStatus(STATUS_UPLOADED);
        rec.setUploadedAt(LocalDateTime.now());
        rec.setPushTime(null);
        rec.setFailReason(null);
        recordMapper.upsert(rec);
        log.info("ReportPush 登记 Agent 已上传报告：sampleCode={} key={}", order.getSampleCode(), idx.getObjectKey());

        OrderRowDto row = new OrderRowDto();
        copyOrderFields(order, row);
        applyRecord(row, rec);
        return row;
    }

    // ==================== 推送 ====================

    /**
     * 推送报告到医院接口；成功→2 推送成功，失败→3 推送失败（可重推）
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderRowDto push(String sampleCode) {
        requireOrder(sampleCode);
        ReportPushRecord rec = recordMapper.findBySampleCode(sampleCode);
        if (rec == null || !StringUtils.hasText(rec.getFileUrl())) {
            throw BusinessException.validationError("该订单尚未上传报告，无法推送（sampleCode=" + sampleCode + "）");
        }

        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("id_code", properties.getIdCode());
        params.add("sampleCode", sampleCode);
        params.add("name", StringUtils.hasText(rec.getPatientName()) ? rec.getPatientName() : "");
        if (isPhoneLike(rec.getMobile())) {
            params.add("mobile", rec.getMobile());
        }
        params.add("file_path", rec.getFileUrl());

        try {
            String url = properties.getHospitalPushUrl();
            if (!StringUtils.hasText(url)) {
                throw new BusinessException("医院推送接口地址未配置（business.report-push.hospital-push-url）", "CONFIG_ERROR");
            }
            org.springframework.web.util.UriComponents uri = UriComponentsBuilder.fromHttpUrl(url)
                    .queryParams(params).build().encode();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            int status;
            String body;
            try {
                ResponseEntity<String> resp = restTemplate.exchange(uri.toUri(), HttpMethod.POST, entity, String.class);
                status = resp.getStatusCode().value();
                body = resp.getBody();
            } catch (HttpStatusCodeException e) {
                status = e.getStatusCode().value();
                body = e.getResponseBodyAsString();
            }
            log.info("报告推送响应：sampleCode={} status={} body={}", sampleCode, status, body);

            if (isPushSuccess(status, body)) {
                rec.setPushStatus(STATUS_PUSH_SUCCESS);
                rec.setPushTime(LocalDateTime.now());
                rec.setFailReason(null);
            } else {
                rec.setPushStatus(STATUS_PUSH_FAILED);
                rec.setPushTime(LocalDateTime.now());
                rec.setFailReason(truncate("HTTP " + status + "：" + body, 1000));
            }
        } catch (RestClientException e) {
            log.error("报告推送调用异常：sampleCode={}", sampleCode, e);
            rec.setPushStatus(STATUS_PUSH_FAILED);
            rec.setPushTime(LocalDateTime.now());
            rec.setFailReason(truncate("调用医院接口异常：" + e.getMessage(), 1000));
        }
        recordMapper.upsert(rec);

        OrderRowDto row = new OrderRowDto();
        OrderRowDto order = orderMapper.findBySampleCode(sampleCode);
        if (order != null) {
            copyOrderFields(order, row);
        }
        row.setSampleCode(sampleCode);
        applyRecord(row, rec);
        fillHospitalIds(List.of(row));
        return row;
    }

    /**
     * 判断推送是否成功：HTTP 2xx 且（无 code 字段或 code∈{200,0,success}）
     */
    private boolean isPushSuccess(int httpStatus, String body) {
        if (httpStatus < 200 || httpStatus >= 300) {
            return false;
        }
        if (body == null || body.isBlank()) {
            return true;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode code = node.get("code");
            if (code == null) {
                return true;
            }
            String cs = code.asText();
            return "200".equals(cs) || "0".equals(cs) || "success".equalsIgnoreCase(cs);
        } catch (Exception e) {
            // 非 JSON 响应：HTTP 2xx 视为成功
            return true;
        }
    }

    // ==================== 批量上传并推送 ====================

    /**
     * 一键批量：为多个订单智能匹配报告 → 上传 RustFS → 推送给医院（单条失败不影响其他条）
     * <p>
     * 注意：循环内自调用 confirmUpload/push，方法上的 @Transactional 不会经代理生效，
     * 但每条记录通过 SqlSessionTemplate 无事务自动提交，S3 上传失败即抛异常不落记录，
     * 单条一致性可保证；整体无跨条事务要求。
     * </p>
     *
     * @param sampleCodes 采样编码列表（1~100 条）
     */
    public List<BatchItemResult> batchUploadAndPush(List<String> sampleCodes) {
        if (sampleCodes == null || sampleCodes.isEmpty()) {
            throw BusinessException.validationError("请至少选择一个订单");
        }
        if (sampleCodes.size() > 100) {
            throw BusinessException.validationError("单次批量操作最多 100 条，请分批操作");
        }
        List<BatchItemResult> results = new ArrayList<>();
        for (String code : sampleCodes) {
            BatchItemResult item = new BatchItemResult();
            item.setSampleCode(code);
            try {
                confirmUpload(code, null);
                OrderRowDto pushed = push(code);
                item.setSuccess(true);
                item.setPushStatus(pushed.getPushStatus());
                if (pushed.getPushStatus() == STATUS_PUSH_SUCCESS) {
                    item.setMessage("推送成功");
                } else {
                    item.setMessage("已上传，但推送失败：" + pushed.getFailReason());
                }
            } catch (Exception e) {
                item.setSuccess(false);
                item.setPushStatus(STATUS_NOT_UPLOADED);
                item.setMessage(e.getMessage());
                log.warn("批量上传推送失败：sampleCode={} 原因={}", code, e.getMessage());
            }
            results.add(item);
        }
        return results;
    }

    // ==================== 删除 ====================

    /**
     * 删除报告记录并清理 RustFS 对象（状态回到未上传）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String sampleCode) {
        requireOrder(sampleCode);
        ReportPushRecord rec = recordMapper.findBySampleCode(sampleCode);
        if (rec == null) {
            return;
        }
        if (StringUtils.hasText(rec.getFileObjectKey())) {
            try {
                reportPushS3Client.deleteObject(DeleteObjectRequest.builder()
                        .bucket(s3Properties.getBucketName())
                        .key(rec.getFileObjectKey())
                        .build());
            } catch (Exception e) {
                log.warn("删除报告时清理 RustFS 对象失败（继续删除记录）：key={}", rec.getFileObjectKey(), e);
            }
        }
        recordMapper.deleteBySampleCode(sampleCode);
    }

    // ==================== 内部工具 ====================

    private OrderRowDto requireOrder(String sampleCode) {
        if (!StringUtils.hasText(sampleCode)) {
            throw BusinessException.validationError("采样编码不能为空");
        }
        OrderRowDto order = orderMapper.findBySampleCode(sampleCode);
        if (order == null) {
            throw BusinessException.notFound("订单不存在：" + sampleCode);
        }
        return order;
    }

    private void copyOrderFields(OrderRowDto from, OrderRowDto to) {
        to.setSampleCode(from.getSampleCode());
        to.setPatientName(from.getPatientName());
        to.setContactInfo(from.getContactInfo());
        to.setAgentName(from.getAgentName());
        to.setHospitalId(from.getHospitalId());
        to.setSellerName(from.getSellerName());
        to.setArriveDate(from.getArriveDate());
        to.setOutputDir(from.getOutputDir());
        to.setReportOrNot(from.getReportOrNot());
    }

    private void applyRecord(OrderRowDto row, ReportPushRecord rec) {
        row.setPushStatus(rec.getPushStatus());
        row.setFileName(rec.getFileName());
        row.setFileUrl(rec.getFileUrl());
        row.setFileSize(rec.getFileSize());
        row.setPushTime(rec.getPushTime() != null ? rec.getPushTime().format(DATETIME_FMT) : null);
        row.setFailReason(rec.getFailReason());
        row.setUploadedAt(rec.getUploadedAt() != null ? rec.getUploadedAt().format(DATETIME_FMT) : null);
    }

    /**
     * 报告目录：{base-path}/{销售}/{机构}
     */
    private Path resolveReportDir(String seller, String agent) {
        String base = properties.getBasePath();
        if (!StringUtils.hasText(base)) {
            throw new BusinessException("报告根目录未配置（business.report-push.base-path）", "CONFIG_ERROR");
        }
        return Path.of(base, sanitizeDirName(seller), sanitizeDirName(agent));
    }

    /**
     * 目录名清洗：去除非法字符与路径穿越
     */
    private String sanitizeDirName(String s) {
        if (!StringUtils.hasText(s)) {
            return "_";
        }
        String t = s.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (t.isEmpty() || t.equals(".") || t.equals("..")) {
            return "_";
        }
        return t;
    }

    private List<String> listPdfFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(p -> Files.isRegularFile(p))
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            log.warn("扫描报告目录失败：dir={}", dir, e);
            return List.of();
        }
    }

    /**
     * RustFS 对象 key：{hospitalId}/{yyyy}/{MM}/{sampleCode}_{文件名}（独立桶 fmt-report-push）
     */
    private String buildObjectKey(String hospitalId, String sampleCode, String filename) {
        String name = filename == null ? "report.pdf" : filename.replace('\\', '/');
        int idx = name.lastIndexOf('/');
        if (idx >= 0) {
            name = name.substring(idx + 1);
        }
        return hospitalId + "/" + LocalDate.now().format(YEAR_MONTH) + "/" + sampleCode + "_" + name;
    }

    /**
     * 公开读 URL：{endpoint}/{bucket}/{key}
     */
    private String buildPublicUrl(String objectKey) {
        String endpoint = trimSlash(s3Properties.getEndpoint());
        String bucket = s3Properties.getBucketName();
        return endpoint + "/" + bucket + "/" + objectKey;
    }

    private long safeSize(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0L;
        }
    }

    /**
     * 手机号判断：联系人字段可能存姓名/备注等，仅当为 7~20 位数字时视为手机号
     */
    private boolean isPhoneLike(String s) {
        if (!StringUtils.hasText(s)) {
            return false;
        }
        int digits = 0;
        for (char c : s.toCharArray()) {
            if (Character.isDigit(c)) {
                digits++;
            }
        }
        return digits >= 7 && digits <= 20;
    }

    private String trimSlash(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        while (t.startsWith("/")) {
            t = t.substring(1);
        }
        while (t.endsWith("/")) {
            t = t.substring(0, t.length() - 1);
        }
        return t;
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
