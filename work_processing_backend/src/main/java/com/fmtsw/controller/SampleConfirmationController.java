package com.fmtsw.controller;

import com.fmtsw.dto.SampleConfirmationRequest;
import com.fmtsw.dto.SampleConfirmationResponse;
import com.fmtsw.service.SampleConfirmationService;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 样品确认收到控制器
 */
@RestController
@RequestMapping("/api/sample")
public class SampleConfirmationController {
    
    private static final Logger logger = LoggerFactory.getLogger(SampleConfirmationController.class);
    
    @Autowired
    private SampleConfirmationService sampleConfirmationService;
    
    /**
     * 确认样品收到接口
     */
    @PreAuthorize("hasAuthority('sample:confirmReceived')")
    @PostMapping("/confirm-received")
    public ResponseEntity<SampleConfirmationResponse> confirmSampleReceived(
            @Valid @RequestBody SampleConfirmationRequest request) {
        
        logger.info("接收到样品确认收到请求：{}", request);
        
        try {
            SampleConfirmationResponse response = sampleConfirmationService.confirmSampleReceived(request);
            
            if ("0".equals(response.getCode())) {
                logger.info("样品确认收到成功：{}", response);
            } else {
                logger.warn("样品确认收到业务逻辑失败：{}", response);
            }
            // 业务逻辑错误也应该返回200状态码，通过response.code来区分成功和失败
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("样品确认收到接口异常", e);
            SampleConfirmationResponse errorResponse = SampleConfirmationResponse.error("服务器内部错误");
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
}
