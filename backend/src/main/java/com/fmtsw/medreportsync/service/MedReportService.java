package com.fmtsw.medreportsync.service;

import com.fmtsw.dto.PageResult;
import com.fmtsw.exception.BusinessException;
import com.fmtsw.medreportsync.dto.MedReportFileDto;
import com.fmtsw.medreportsync.dto.MedReportQueryRequest;
import com.fmtsw.medreportsync.entity.MedReportFile;
import com.fmtsw.medreportsync.mapper.MedReportFileMapper;
import com.fmtsw.service.RustfsS3FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 第三方报告文件业务服务
 * <p>
 * 负责报告上传（RustFS + 记录表）、更新（替换文件）、删除，以及按医院/服务单号/时间范围查询，
 * 查询结果附带限时下载 URL。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MedReportService {

    private final MedReportFileMapper reportFileMapper;
    private final RustfsS3FileService s3FileService;

    @Value("${business.medreport-sync.presigned-url-expire-minutes:30}")
    private long presignedUrlExpireMinutes;

    @Value("${business.medreport-sync.default-page-size:20}")
    private int defaultPageSize;

    /**
     * 条件分页查询报告（hospitalId 必填，保证数据隔离）
     */
    public PageResult<MedReportFileDto> queryReports(String hospitalId, MedReportQueryRequest request) {
        if (!StringUtils.hasText(hospitalId)) {
            throw BusinessException.validationError("缺少医院编号 hospitalId");
        }
        int page = request.getPage() == null || request.getPage() < 1 ? 1 : request.getPage();
        int size = request.getSize() == null || request.getSize() < 1 ? defaultPageSize : request.getSize();
        int offset = (page - 1) * size;

        long total = reportFileMapper.count(hospitalId, request.getServiceBillId(),
                request.getStartTime(), request.getEndTime());
        List<MedReportFile> records = reportFileMapper.query(hospitalId, request.getServiceBillId(),
                request.getStartTime(), request.getEndTime(), offset, size);

        List<MedReportFileDto> dtos = records.stream().map(this::toDto).collect(Collectors.toList());
        return new PageResult<>(dtos, total, size, page);
    }

    /**
     * 上传报告：文件存入 RustFS 并按 {root}/{hospitalId}/{yyyy}/{MM}/{原始文件名} 记录
     */
    @Transactional(rollbackFor = Exception.class)
    public MedReportFileDto uploadReport(String hospitalId, String serviceBillId, MultipartFile file) {
        if (!StringUtils.hasText(serviceBillId)) {
            throw BusinessException.validationError("缺少服务单号 serviceBillId");
        }
        if (file == null || file.isEmpty()) {
            throw BusinessException.validationError("上传文件不能为空");
        }
        if (reportFileMapper.findByHospitalAndBill(hospitalId, serviceBillId.trim()) != null) {
            throw BusinessException.conflict("该订单已上传过报告，如需替换请使用更新功能");
        }
        String filename = file.getOriginalFilename();
        try {
            String objectKey = s3FileService.uploadReport(hospitalId, serviceBillId.trim(),
                    filename, file.getInputStream(), file.getSize());

            MedReportFile record = new MedReportFile();
            record.setHospitalId(hospitalId);
            record.setServiceBillId(serviceBillId.trim());
            record.setS3ObjectKey(objectKey);
            record.setFileName(filename);
            record.setFileSize(file.getSize());
            record.setReportTime(LocalDateTime.now());
            record.setCreatedAt(LocalDateTime.now());
            record.setUpdatedAt(LocalDateTime.now());
            reportFileMapper.insert(record);
            return toDto(record);
        } catch (IOException e) {
            log.error("报告上传失败：hospitalId={} serviceBillId={}", hospitalId, serviceBillId, e);
            throw new BusinessException("报告文件读取失败：" + e.getMessage(), "FILE_IO_ERROR");
        }
    }

    /**
     * 更新报告：用新文件替换已上传的报告（文件名变化时同步删除旧对象）
     */
    @Transactional(rollbackFor = Exception.class)
    public MedReportFileDto updateReport(Long id, MultipartFile file) {
        MedReportFile record = reportFileMapper.findById(id);
        if (record == null) {
            throw BusinessException.notFound("报告记录不存在：" + id);
        }
        if (file == null || file.isEmpty()) {
            throw BusinessException.validationError("上传文件不能为空");
        }
        String filename = file.getOriginalFilename();
        try {
            String newKey = s3FileService.uploadReport(record.getHospitalId(), record.getServiceBillId(),
                    filename, file.getInputStream(), file.getSize());
            if (!newKey.equals(record.getS3ObjectKey())) {
                // 文件名变化 → 旧对象删除，避免残留
                try {
                    s3FileService.deleteObject(record.getS3ObjectKey());
                } catch (Exception e) {
                    log.warn("更新报告时删除旧对象失败（忽略）：key={}", record.getS3ObjectKey(), e);
                }
            }
            record.setS3ObjectKey(newKey);
            record.setFileName(filename);
            record.setFileSize(file.getSize());
            record.setReportTime(LocalDateTime.now());
            record.setUpdatedAt(LocalDateTime.now());
            reportFileMapper.update(record);
            return toDto(record);
        } catch (IOException e) {
            log.error("报告更新失败：id={}", id, e);
            throw new BusinessException("报告文件读取失败：" + e.getMessage(), "FILE_IO_ERROR");
        }
    }

    /**
     * 删除报告：删除记录并清理 RustFS 对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteReport(Long id) {
        MedReportFile record = reportFileMapper.findById(id);
        if (record == null) {
            throw BusinessException.notFound("报告记录不存在：" + id);
        }
        try {
            s3FileService.deleteObject(record.getS3ObjectKey());
        } catch (Exception e) {
            log.warn("删除报告时清理 RustFS 对象失败（继续删除记录）：key={}", record.getS3ObjectKey(), e);
        }
        reportFileMapper.deleteById(id);
    }

    private MedReportFileDto toDto(MedReportFile record) {
        MedReportFileDto dto = new MedReportFileDto();
        dto.setId(record.getId());
        dto.setHospitalId(record.getHospitalId());
        dto.setServiceBillId(record.getServiceBillId());
        dto.setFileName(record.getFileName());
        dto.setFileSize(record.getFileSize());
        dto.setReportTime(record.getReportTime());
        dto.setCreatedAt(record.getCreatedAt());
        try {
            dto.setDownloadUrl(s3FileService.generatePresignedUrl(record.getS3ObjectKey(), presignedUrlExpireMinutes));
        } catch (Exception e) {
            log.warn("生成报告下载链接失败：key={}", record.getS3ObjectKey(), e);
        }
        return dto;
    }
}
