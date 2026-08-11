package com.fmtsw.controller;

import com.fmtsw.dto.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 全局错误控制器
 * 处理Spring Boot的默认错误页面，避免ClientAbortException
 */
@RestController
@Slf4j
public class ErrorControllerImpl implements ErrorController {

    /**
     * 处理所有错误请求
     * 这个方法会捕获所有未被其他控制器处理的请求，包括错误页面
     */
    @RequestMapping("/error")
    public ResponseEntity<ApiResponse<Void>> handleError(HttpServletRequest request, HttpServletResponse response) {
        try {
            // 获取错误信息
            Integer statusCode = (Integer) request.getAttribute("jakarta.servlet.error.status_code");
            String errorMessage = (String) request.getAttribute("jakarta.servlet.error.message");
            String requestUri = (String) request.getAttribute("jakarta.servlet.error.request_uri");

            HttpStatus status = statusCode != null ? HttpStatus.valueOf(statusCode) : HttpStatus.INTERNAL_SERVER_ERROR;
            String message = errorMessage != null ? errorMessage : "系统内部错误";

            log.warn("处理错误页面请求: URI={}, status={}, message={}",
                    requestUri != null ? requestUri : "unknown", status.value(), message);

            // 构建错误响应
            ApiResponse<Void> errorResponse = ApiResponse.error(message);

            // 返回适当的HTTP状态码和JSON响应
            return ResponseEntity.status(status)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(errorResponse);

        } catch (Exception e) {
            // 如果在处理错误时又发生异常，记录日志但不抛出
            log.error("处理错误页面时发生异常", e);

            // 返回通用错误响应
            ApiResponse<Void> fallbackResponse = ApiResponse.error("系统内部错误");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(fallbackResponse);
        }
    }
}
