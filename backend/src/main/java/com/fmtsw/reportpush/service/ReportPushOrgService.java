package com.fmtsw.reportpush.service;

import com.fmtsw.exception.BusinessException;
import com.fmtsw.reportpush.dto.UserOrgDto;
import com.fmtsw.reportpush.entity.ReportHospital;
import com.fmtsw.reportpush.entity.ReportUserOrg;
import com.fmtsw.reportpush.mapper.ReportHospitalMapper;
import com.fmtsw.reportpush.mapper.ReportUserOrgMapper;
import com.fmtsw.reportpush.ordermapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 销售用户-机构绑定 & 机构-医院编号映射管理（超管维护）
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportPushOrgService {

    private final ReportUserOrgMapper userOrgMapper;
    private final ReportHospitalMapper hospitalMapper;
    private final OrderMapper orderMapper;

    /**
     * 绑定列表（联 sys_user 展示）
     */
    public List<UserOrgDto> listBindings() {
        return userOrgMapper.listWithUser();
    }

    /**
     * 新增绑定（校验机构名存在于订单库；重复绑定返回冲突）
     */
    @Transactional(rollbackFor = Exception.class)
    public void addBinding(Long userId, String agentName) {
        if (userId == null) {
            throw BusinessException.validationError("用户ID不能为空");
        }
        if (!StringUtils.hasText(agentName)) {
            throw BusinessException.validationError("机构名不能为空");
        }
        List<String> agents = orderMapper.listAgents();
        if (!agents.contains(agentName.trim())) {
            throw BusinessException.validationError("订单库中不存在该机构：" + agentName);
        }
        ReportUserOrg binding = new ReportUserOrg();
        binding.setUserId(userId);
        binding.setAgentName(agentName.trim());
        try {
            userOrgMapper.insert(binding);
        } catch (DuplicateKeyException e) {
            throw BusinessException.conflict("该用户已绑定此机构：" + agentName);
        }
    }

    /**
     * 删除绑定
     */
    public void removeBinding(Long userId, String agentName) {
        userOrgMapper.delete(userId, agentName);
    }

    // ==================== 机构-医院编号映射（超管维护） ====================

    /**
     * 医院编号映射列表
     */
    public List<ReportHospital> listHospitals() {
        return hospitalMapper.findAll();
    }

    /**
     * 新增医院编号映射（校验机构存在、编号不重复）
     */
    @Transactional(rollbackFor = Exception.class)
    public void addHospital(String hospitalId, String agentName, String remark) {
        validateAgentExists(agentName);
        ReportHospital hospital = new ReportHospital();
        hospital.setHospitalId(hospitalId.trim());
        hospital.setAgentName(agentName.trim());
        hospital.setRemark(remark);
        try {
            hospitalMapper.insert(hospital);
        } catch (DuplicateKeyException e) {
            throw BusinessException.conflict("医院编号或机构名已存在映射：" + hospitalId + " / " + agentName);
        }
    }

    /**
     * 更新医院编号映射（可改编号/机构/备注）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateHospital(Long id, String hospitalId, String agentName, String remark) {
        ReportHospital existing = hospitalMapper.findAll().stream()
                .filter(h -> h.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> BusinessException.notFound("医院编号映射不存在：" + id));
        validateAgentExists(agentName);
        existing.setHospitalId(hospitalId.trim());
        existing.setAgentName(agentName.trim());
        existing.setRemark(remark);
        try {
            hospitalMapper.update(existing);
        } catch (DuplicateKeyException e) {
            throw BusinessException.conflict("医院编号或机构名已存在映射：" + hospitalId + " / " + agentName);
        }
    }

    /**
     * 删除医院编号映射
     */
    public void removeHospital(Long id) {
        hospitalMapper.deleteById(id);
    }

    private void validateAgentExists(String agentName) {
        if (!StringUtils.hasText(agentName)) {
            throw BusinessException.validationError("机构名不能为空");
        }
        List<String> agents = orderMapper.listAgents();
        if (!agents.contains(agentName.trim())) {
            throw BusinessException.validationError("订单库中不存在该机构：" + agentName);
        }
    }
}
