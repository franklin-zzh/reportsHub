package com.fmtsw.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;

/**
 * 为 WebSocket 连接分配可识别的 Principal，便于针对单个用户推送消息
 */
@Slf4j
@Component
public class JwtPrincipalHandshakeHandler extends DefaultHandshakeHandler {

    @Override
    protected Principal determineUser(@NonNull ServerHttpRequest request,
                                      @NonNull WebSocketHandler wsHandler,
                                      @NonNull Map<String, Object> attributes) {
        String username = (String) attributes.getOrDefault("username", null);
        Long userId = (Long) attributes.getOrDefault("userId", null);

        String principalName;
        if (username != null && !username.isBlank()) {
            principalName = username;
        } else if (userId != null) {
            principalName = "user-" + userId;
        } else {
            principalName = "anon-" + UUID.randomUUID();
        }

        return new StompPrincipal(principalName);
    }

    private record StompPrincipal(String name) implements Principal {
        @Override
        public String getName() {
            return name;
        }
    }
}

