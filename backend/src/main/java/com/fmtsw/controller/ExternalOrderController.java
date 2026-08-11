package com.fmtsw.controller;

import com.fmtsw.config.ExternalApiServerProperties;
import com.fmtsw.dto.ApiResponse;
import com.fmtsw.dto.ExternalOrderQueryRequest;
import com.fmtsw.dto.HospitalOrderPushRequest;
import com.fmtsw.dto.HospitalOrderPushResponse;
import com.fmtsw.dto.OrderInfoDto;
import com.fmtsw.dto.PageResult;
import com.fmtsw.service.OrderInfoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 第三方标准订单查询接口
 * <p>
 * 供其他医院/外部系统调用，与专门定制的 LIMS 实验结果接口分离。
 * 当前提供按服务单ID、医院订单号、患者姓名、医院ID、状态、时间范围等条件分页查询已落库订单的能力。
 * </p>
 * <p>
 * 调用方式：
 * <pre>
 * POST /api/external/order/query
 * Header: X-App-Key=xxx, X-App-Secret=xxx
 * Body: { "hospitalId":"H001", "page":1, "size":10 }
 * </pre>
 * </p>
 */
@RestController
@RequestMapping("/api/external/order")
@RequiredArgsConstructor
@Slf4j
public class ExternalOrderController {

    private final OrderInfoService orderInfoService;
    private final ExternalApiServerProperties externalApiServerProperties;

    /**
     * 第三方标准订单查询
     *
     * @param appKey    请求头 X-App-Key
     * @param appSecret 请求头 X-App-Secret
     * @param request   查询请求
     * @return 分页订单数据
     */
    @PostMapping("/query")
    public ApiResponse<PageResult<OrderInfoDto>> queryOrders(
            @RequestHeader(value = "X-App-Key", required = false) String appKey,
            @RequestHeader(value = "X-App-Secret", required = false) String appSecret,
            @RequestBody ExternalOrderQueryRequest request) {
        try {
            authenticate(appKey, appSecret, request.getHospitalId());
            PageResult<OrderInfoDto> result = orderInfoService.queryOrdersByExternalRequest(request);
            return ApiResponse.success(result);
        } catch (IllegalArgumentException e) {
            log.warn("第三方查询鉴权参数缺失：{}", e.getMessage());
            return ApiResponse.custom(401, e.getMessage(), null);
        } catch (SecurityException e) {
            log.warn("第三方查询鉴权失败：{}", e.getMessage());
            return ApiResponse.custom(403, e.getMessage(), null);
        } catch (Exception e) {
            log.error("第三方标准查询订单异常", e);
            return ApiResponse.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 第三方下单推送：接收医院LIS系统推送的订单
     * <p>
     * 医院有新病人后，LIS 系统主动把病人的姓名、条码号（barCode）、标本等信息推送给本系统。
     * 本接口是流程的第一步（医院下单），接收端。
     * </p>
     *
     * @param appKey    请求头 X-App-Key
     * @param appSecret 请求头 X-App-Secret
     * @param request   下单推送请求
     * @return 标准响应：{ "code": 200, "message": "下单成功", "data": null }
     */
    @PostMapping("/push/hos002")
    public HospitalOrderPushResponse pushOrder(
            @RequestHeader(value = "X-App-Key", required = false) String appKey,
            @RequestHeader(value = "X-App-Secret", required = false) String appSecret,
            @Valid @RequestBody HospitalOrderPushRequest request) {
        try {
            authenticatePush(appKey, appSecret);
            return orderInfoService.receiveHospitalOrderPush(request);
        } catch (SecurityException e) {
            log.warn("第三方下单推送鉴权失败：{}", e.getMessage());
            return HospitalOrderPushResponse.error(403, "鉴权失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("第三方下单推送异常", e);
            return HospitalOrderPushResponse.error(500, "系统异常：" + e.getMessage());
        }
    }

    /**
     * AppKey + AppSecret 鉴权，并校验医院数据权限
     */
    private void authenticate(String appKey, String appSecret, String hospitalId) {
        if (!externalApiServerProperties.isEnabled()) {
            log.debug("外部接口服务端鉴权已关闭");
            return;
        }
        if (appKey == null || appKey.trim().isEmpty() || appSecret == null || appSecret.trim().isEmpty()) {
            throw new IllegalArgumentException("缺少 X-App-Key 或 X-App-Secret 请求头");
        }

        ExternalApiServerProperties.Client matched = externalApiServerProperties.getClients().values().stream()
                .filter(client -> appKey.trim().equals(client.getAppKey())
                        && appSecret.trim().equals(client.getAppSecret()))
                .findFirst()
                .orElseThrow(() -> new SecurityException("AppKey 或 AppSecret 无效"));

        if (!isHospitalAllowed(matched, hospitalId)) {
            throw new SecurityException("无权查询该医院数据，请检查 hospitalId 或联系管理员开通权限");
        }
    }

    /**
     * AppKey + AppSecret 鉴权（无 hospitalId 校验版本，用于下单推送）
     */
    private void authenticatePush(String appKey, String appSecret) {
        if (!externalApiServerProperties.isEnabled()) {
            log.debug("外部接口服务端鉴权已关闭");
            return;
        }
        if (appKey == null || appKey.trim().isEmpty() || appSecret == null || appSecret.trim().isEmpty()) {
            throw new SecurityException("缺少 X-App-Key 或 X-App-Secret 请求头");
        }

        externalApiServerProperties.getClients().values().stream()
                .filter(client -> appKey.trim().equals(client.getAppKey())
                        && appSecret.trim().equals(client.getAppSecret()))
                .findFirst()
                .orElseThrow(() -> new SecurityException("AppKey 或 AppSecret 无效"));
    }

    /**
     * 判断客户端是否有权限查询指定医院数据
     */
    private boolean isHospitalAllowed(ExternalApiServerProperties.Client client, String hospitalId) {
        String allowed = client.getAllowedHospitalIds();
        if (allowed == null || "*".equals(allowed.trim())) {
            return true;
        }
        if (hospitalId == null || hospitalId.trim().isEmpty()) {
            return false;
        }
        return Arrays.stream(allowed.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(hospitalId.trim()::equals);
    }

    /**
     * 统一处理 DTO 参数校验失败（@Valid 触发）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public HospitalOrderPushResponse handleValidationError(MethodArgumentNotValidException ex) {
        String errorMsg = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .filter(msg -> msg != null)
                .collect(Collectors.joining("; "));
        log.warn("第三方下单推送参数校验失败: {}", errorMsg);
        return HospitalOrderPushResponse.error(400, errorMsg);
    }
}
