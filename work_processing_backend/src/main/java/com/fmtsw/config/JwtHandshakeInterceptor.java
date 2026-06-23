package com.fmtsw.config;

import com.fmtsw.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 握手拦截器，校验 JWT
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        try {
            if (request instanceof ServletServerHttpRequest servletRequest) {
                var httpRequest = servletRequest.getServletRequest();
                String token = httpRequest.getParameter("token");
                
                if (token == null || token.isBlank()) {
                    // 兼容从 Header 里取 Authorization: Bearer xxx
                    String authHeader = httpRequest.getHeader(HttpHeaders.AUTHORIZATION);
                    if (authHeader != null && authHeader.startsWith("Bearer ")) {
                        token = authHeader.substring(7);
                    }
                }
                if (token == null || token.isBlank()) {
                    log.warn("WebSocket握手缺少token，拒绝连接");
                    return false;
                }
                
                Claims claims = jwtTokenProvider.parseToken(token);
                Long userId = claims.get("uid", Long.class);
                String username = claims.getSubject();
                attributes.put("userId", userId);
                attributes.put("username", username);
                
                return true;
            }
        } catch (Exception ex) {
            log.warn("WebSocket JWT校验失败: {}", ex.getMessage());
        }
        return false;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
        // no-op
    }
}


