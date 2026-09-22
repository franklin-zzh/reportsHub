package com.fmtsw.reporthub.service;

import com.fmtsw.reportpush.dto.OrderRowDto;
import com.fmtsw.reportpush.ordermapper.OrderMapper;
import com.fmtsw.reporthub.entity.HubHospitalConfig;
import com.fmtsw.reporthub.mapper.HubHospitalConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 双编码翻译与解析服务
 * <p>
 * 桥接实验室内部【送检编号】(sample_id) 与医院端【样本管编码】(tube_id / barCode)，
 * 以及机构到医院配置的关联解析。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportCodeResolver {

    private final OrderMapper orderMapper;
    private final HubHospitalConfigMapper hospitalConfigMapper;

    /**
     * 根据实验室送检单号解析订单信息
     */
    public OrderRowDto resolveBySampleCode(String sampleCode) {
        if (sampleCode == null || sampleCode.trim().isEmpty()) {
            return null;
        }
        try {
            return orderMapper.findBySampleCode(sampleCode.trim());
        } catch (Exception e) {
            log.warn("从订单库根据 sampleCode 查询失败: {}", sampleCode, e);
            return null;
        }
    }

    /**
     * 根据样本管编码 (医院条码) 解析订单信息
     */
    public OrderRowDto resolveByTubeId(String tubeId) {
        if (tubeId == null || tubeId.trim().isEmpty()) {
            return null;
        }
        try {
            return orderMapper.findByTubeId(tubeId.trim());
        } catch (Exception e) {
            log.warn("从订单库根据 tubeId 查询失败: {}", tubeId, e);
            return null;
        }
    }

    /**
     * 根据机构名匹配医院配置 (支持全称匹配)
     */
    public HubHospitalConfig resolveHospitalByAgentName(String agentName) {
        if (agentName == null || agentName.trim().isEmpty()) {
            return null;
        }
        return hospitalConfigMapper.selectByAgentName(agentName.trim());
    }

    /**
     * 根据医院编号获取医院配置
     */
    public HubHospitalConfig resolveHospitalById(String hospitalId) {
        if (hospitalId == null || hospitalId.trim().isEmpty()) {
            return null;
        }
        return hospitalConfigMapper.selectByHospitalId(hospitalId.trim());
    }
}
