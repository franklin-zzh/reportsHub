package com.fmtsw.medreportsync.service;

import com.fmtsw.exception.BusinessException;
import com.fmtsw.medreportsync.entity.MedHospitalConfig;
import com.fmtsw.medreportsync.mapper.MedHospitalConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

/**
 * 第三方医院访问鉴权服务
 * <p>
 * 第三方调用报告查询接口时，需在请求头携带：
 * X-Hospital-Name（医院名称）、X-Access-Key、X-Access-Secret。
 * 三者与 med_hospital_config 中启用状态的医院配置一致才放行，
 * 且查询范围强制限定为该医院的 hospital_id（只能查询自己的订单/报告）。
 * </p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MedReportSyncAuthService {

    private final MedHospitalConfigMapper configMapper;

    /**
     * 医院凭证鉴权
     *
     * @param hospitalName 请求头 X-Hospital-Name（必填）
     * @param accessKey    请求头 X-Access-Key（必填）
     * @param accessSecret 请求头 X-Access-Secret（必填）
     * @return 启用状态的医院配置
     * @throws BusinessException 凭证缺失 / 无效 / 医院停用 / 名称不匹配
     */
    public MedHospitalConfig authenticate(String hospitalName, String accessKey, String accessSecret) {
        if (!StringUtils.hasText(accessKey) || !StringUtils.hasText(accessSecret)) {
            throw BusinessException.validationError("缺少访问凭证：请携带 X-Access-Key 和 X-Access-Secret 请求头");
        }
        if (!StringUtils.hasText(hospitalName)) {
            throw BusinessException.validationError("缺少医院名称：请携带 X-Hospital-Name 请求头");
        }
        // Tomcat 按 ISO-8859-1 解码请求头，中文 UTF-8 字节会变成乱码；
        // 若字符串所有字符都在 ISO-8859-1 范围内，说明可能是被错误解码的 UTF-8，转回 UTF-8 比较。
        String normalizedName = normalizeHeaderValue(hospitalName);
        MedHospitalConfig config = configMapper.findActiveByAccessKey(accessKey.trim());
        if (config == null) {
            throw BusinessException.forbidden("访问密钥无效或医院已被停用");
        }
        if (!config.getAccessSecret().equals(accessSecret.trim())) {
            throw BusinessException.forbidden("访问密钥无效");
        }
        if (!config.getHospitalName().equals(normalizedName.trim())) {
            throw BusinessException.forbidden("医院名称与访问凭证不匹配");
        }
        return config;
    }

    /**
     * 兼容请求头中文解码：
     * <ul>
     *   <li>若 value 存在码点 &gt; 255 的字符（已是正常 Unicode，如框架直接解码为 UTF-8），原样返回；</li>
     *   <li>否则按 ISO-8859-1 编码再以 UTF-8 解码（还原被 Tomcat 错误解码的中文）。纯 ASCII 时转换无副作用。</li>
     * </ul>
     */
    private String normalizeHeaderValue(String value) {
        boolean allIso8859 = true;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0xFF) {
                allIso8859 = false;
                break;
            }
        }
        if (!allIso8859) {
            return value;
        }
        return new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    }
}
