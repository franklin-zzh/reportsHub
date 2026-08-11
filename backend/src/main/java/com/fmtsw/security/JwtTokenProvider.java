package com.fmtsw.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
public class JwtTokenProvider {

    @Value("${security.jwt.secret}")
    private String secret;

    @Value("${security.jwt.issuer:report-management}")
    private String issuer;

    @Value("${security.jwt.access-token-expire-seconds:7200}")
    private long accessTokenExpireSeconds;

    @Value("${security.jwt.refresh-token-expire-seconds:604800}")
    private long refreshTokenExpireSeconds;

    private Key key;

    @PostConstruct
    public void init() {
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String generateAccessToken(UserPrincipal principal, List<String> permissions) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(accessTokenExpireSeconds);

        // 只在 JWT 中保存精简后的角色编码，避免序列化整个实体对象（包含 LocalDateTime 等复杂类型）
        List<String> roleCodes = principal.getRoles().stream()
                .map(com.fmtsw.entity.SysRole::getCode)
                .collect(Collectors.toList());

        return Jwts.builder()
                .setSubject(principal.getUsername())
                .setIssuer(issuer)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiry))
                .addClaims(Map.of(
                        "uid", principal.getUserId(),
                        "roles", roleCodes,
                        "perms", permissions
                ))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public String generateRefreshToken(UserPrincipal principal) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(refreshTokenExpireSeconds);

        return Jwts.builder()
                .setSubject(principal.getUsername())
                .setIssuer(issuer)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiry))
                .claim("uid", principal.getUserId())
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public long getAccessTokenExpireSeconds() {
        return accessTokenExpireSeconds;
    }

    public long getRefreshTokenExpireSeconds() {
        return refreshTokenExpireSeconds;
    }
}

