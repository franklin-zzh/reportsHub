package com.fmtsw.config;

import com.fmtsw.security.CustomUserDetailsService;
import com.fmtsw.security.JwtAuthenticationFilter;
import com.fmtsw.security.RestAccessDeniedHandler;
import com.fmtsw.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .userDetailsService(userDetailsService)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/api/auth/**",
                                "/ws/**",
                                "/error",
                                "/api/order/notify",
                                "/api/external/**",    // 放行第三方标准接口，由接口自身做 AppKey 鉴权
                                "/api/medreportsync/thirdparty/**",  // 放行 MedReportSync 第三方查询，由接口自身做医院凭证鉴权
                                "/api/reportpush/agent/**",  // 放行本地报告服务器 Agent 同步接口，由接口自身做 X-Agent-Token 鉴权
                                "/api/open/**",        // 放行 ReportHub 开放接口（只读直链、Pull查询、ACK回执、Agent上报）
                                "/swagger-ui/**",      // 放行 Swagger UI 的所有静态资源 (HTML, JS, CSS 等)
                                "/v3/api-docs/**"      // 放行 OpenAPI 的核心 JSON 数据接口 (极其重要)

                        ).permitAll()
                        // 允许所有 OPTIONS 请求以支持 CORS 预检
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 全局只要求已认证，具体接口权限由方法或路径级注解控制
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .accessDeniedHandler(restAccessDeniedHandler)
                );

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder(
            @org.springframework.beans.factory.annotation.Value("${security.password.bcrypt-strength:12}") int strength) {
        return new BCryptPasswordEncoder(Math.max(strength, 10));
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    /**
     * 放宽 HTTP 请求头校验，允许请求头值包含中文等非 ASCII 字符。
     * <p>
     * Spring Security 默认的 StrictHttpFirewall 只允许请求头值为可见 ASCII 字符，
     * 会直接拒绝携带中文请求头（如 MedReportSync 第三方接口的 X-Hospital-Name: 示例医院）的请求，
     * 抛出 RequestRejectedException 导致接口返回 500。此处自定义 firewall 放行所有请求头值。
     * </p>
     */
    @Bean
    public HttpFirewall httpFirewall() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        // 放行所有请求头值（含中文），仅保留对请求方法/URL 等默认限制
        firewall.setAllowedHeaderValues(headerValue -> true);
        return firewall;
    }
}

