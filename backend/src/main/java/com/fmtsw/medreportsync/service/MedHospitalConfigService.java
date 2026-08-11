package com.fmtsw.medreportsync.service;

import com.fmtsw.exception.BusinessException;
import com.fmtsw.medreportsync.dto.MedHospitalConfigRequest;
import com.fmtsw.medreportsync.entity.MedHospitalConfig;
import com.fmtsw.medreportsync.mapper.MedHospitalConfigMapper;
import com.fmtsw.medreportsync.mapper.MedReportFileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 第三方医院配置管理服务（管理端维护）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MedHospitalConfigService {

    private final MedHospitalConfigMapper configMapper;
    private final MedReportFileMapper reportFileMapper;

    /**
     * 医院列表
     */
    public List<MedHospitalConfig> list() {
        return configMapper.findAll();
    }

    /**
     * 新增医院（accessKey/accessSecret 为空时自动生成）
     */
    @Transactional(rollbackFor = Exception.class)
    public MedHospitalConfig create(MedHospitalConfigRequest request) {
        if (configMapper.findByHospitalId(request.getHospitalId().trim()) != null) {
            throw BusinessException.conflict("医院编号已存在：" + request.getHospitalId());
        }
        MedHospitalConfig config = new MedHospitalConfig();
        config.setHospitalId(request.getHospitalId().trim());
        config.setHospitalName(request.getHospitalName().trim());
        config.setAccessKey(StringUtils.hasText(request.getAccessKey())
                ? request.getAccessKey().trim() : generateAccessKey());
        config.setAccessSecret(StringUtils.hasText(request.getAccessSecret())
                ? request.getAccessSecret().trim() : generateAccessSecret());
        config.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        config.setRemark(request.getRemark());
        config.setCreatedAt(LocalDateTime.now());
        config.setUpdatedAt(LocalDateTime.now());
        configMapper.insert(config);
        return config;
    }

    /**
     * 更新医院（hospitalId 不允许修改，避免破坏报告记录的归属关系）
     */
    @Transactional(rollbackFor = Exception.class)
    public MedHospitalConfig update(MedHospitalConfigRequest request) {
        MedHospitalConfig config = configMapper.findById(request.getId());
        if (config == null) {
            throw BusinessException.notFound("医院配置不存在：" + request.getId());
        }
        config.setHospitalName(request.getHospitalName().trim());
        if (StringUtils.hasText(request.getAccessKey())) {
            config.setAccessKey(request.getAccessKey().trim());
        }
        if (StringUtils.hasText(request.getAccessSecret())) {
            config.setAccessSecret(request.getAccessSecret().trim());
        }
        config.setStatus(request.getStatus() == null ? config.getStatus() : request.getStatus());
        config.setRemark(request.getRemark());
        config.setUpdatedAt(LocalDateTime.now());
        configMapper.update(config);
        return config;
    }

    /**
     * 删除医院（该医院已存在报告记录时禁止删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        MedHospitalConfig config = configMapper.findById(id);
        if (config == null) {
            throw BusinessException.notFound("医院配置不存在：" + id);
        }
        long cnt = reportFileMapper.count(config.getHospitalId(), null, null, null);
        if (cnt > 0) {
            throw BusinessException.conflict("该医院已有 " + cnt + " 份报告记录，请先删除报告再删除医院");
        }
        configMapper.deleteById(id);
    }

    private String generateAccessKey() {
        return "AK" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
    }

    private String generateAccessSecret() {
        return UUID.randomUUID().toString().replace("-", "").toUpperCase();
    }
}
