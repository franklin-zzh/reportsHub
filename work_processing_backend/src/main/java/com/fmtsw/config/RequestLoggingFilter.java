package com.fmtsw.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import com.fmtsw.service.RequestAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;

/**
 * 请求日志过滤器
 */
@Component
public class RequestLoggingFilter implements Filter {
    
    private static final Logger logger = LoggerFactory.getLogger(RequestLoggingFilter.class);
    
    @Autowired
    private RequestAuditService requestAuditService;
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        // 只记录API请求
        if (httpRequest.getRequestURI().startsWith("/api/")) {
            ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(httpRequest);
            ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(httpResponse);
            
            logger.info("=== 请求开始 ===");
            logger.info("URL: {} {}", httpRequest.getMethod(), httpRequest.getRequestURI());
            logger.info("Content-Type: {}", httpRequest.getContentType());
            
            chain.doFilter(requestWrapper, responseWrapper);
            
            // 记录请求体
            byte[] requestBody = requestWrapper.getContentAsByteArray();
            if (requestBody.length > 0) {
                String requestContent = new String(requestBody, StandardCharsets.UTF_8);
                logger.info("请求体: {}", requestContent);
            }
            
            // 记录响应
            logger.info("响应状态: {}", responseWrapper.getStatus());
            byte[] responseBody = responseWrapper.getContentAsByteArray();
            if (responseBody.length > 0) {
                String responseContent = new String(responseBody, StandardCharsets.UTF_8);
                logger.info("响应体: {}", responseContent);
            }
            logger.info("=== 请求结束 ===");
            
            // 重要：复制响应内容
            responseWrapper.copyBodyToResponse();
            
            try {
                // Resolve client IP (support X-Forwarded-For, X-Real-IP, Forwarded)
                String ip = resolveClientIp(requestWrapper);

                // Resolve username if available
                String username = null;
                try {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth != null) username = auth.getName();
                } catch (Exception ignored) {}

                String endpoint = httpRequest.getRequestURI().replaceFirst("^/+", ""); // normalize
                String method = httpRequest.getMethod();
                int status = responseWrapper.getStatus();

                String reqPayload = requestBody.length > 0 ? new String(requestBody, StandardCharsets.UTF_8) : null;
                String respPayload = responseBody.length > 0 ? new String(responseBody, StandardCharsets.UTF_8) : null;

                // 避免与 ActuatorProxyController 重复写入审计：如果是 /api/actuator/* 路径，则不在过滤器中写入
                if (!httpRequest.getRequestURI().startsWith("/api/actuator")) {
                    if (requestAuditService != null) {
                        requestAuditService.record(username, endpoint, method, ip, status, reqPayload, respPayload);
                    }
                } else {
                    logger.debug("跳过过滤器审计（由 ActuatorProxyController 负责）: {}", httpRequest.getRequestURI());
                }
            } catch (Exception e) {
                logger.warn("记录请求审计失败", e);
            }
        } else {
            chain.doFilter(request, response);
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xfwd = request.getHeader("X-Forwarded-For");
        if (xfwd != null && !xfwd.isBlank()) {
            // X-Forwarded-For 可以包含多个 IP，客户端 IP 在第一个
            String[] parts = xfwd.split(",");
            if (parts.length > 0) return parts[0].trim();
        }
        String xReal = request.getHeader("X-Real-IP");
        if (xReal != null && !xReal.isBlank()) return xReal.trim();
        String forwarded = request.getHeader("Forwarded");
        if (forwarded != null && !forwarded.isBlank()) {
            // Forwarded: for=1.2.3.4; proto=http; by=...
            String[] segments = forwarded.split(";");
            for (String seg : segments) {
                seg = seg.trim();
                if (seg.startsWith("for=")) {
                    String val = seg.substring(4).trim();
                    // 去掉可能的引号
                    if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                        val = val.substring(1, val.length() - 1);
                    }
                    // 如果包含端口，移除
                    int colon = val.indexOf(':');
                    if (colon > 0) val = val.substring(0, colon);
                    return val;
                }
            }
        }
        return request.getRemoteAddr();
    }
}
