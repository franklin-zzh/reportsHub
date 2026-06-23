package com.fmtsw.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * Web配置类
 * 解决Content-Type转换问题
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer
                // 不忽略Accept头，但提供默认处理
                .ignoreAcceptHeader(false)
                // 默认内容类型为JSON
                .defaultContentType(MediaType.APPLICATION_JSON)
                // 配置媒体类型映射
                .mediaType("json", MediaType.APPLICATION_JSON);
    }

    /**
     * 配置消息转换器，支持application/javascript内容类型
     */
    @Override
    public void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
        // 创建一个支持application/javascript的JSON转换器
        MappingJackson2HttpMessageConverter javascriptConverter = new MappingJackson2HttpMessageConverter();
        javascriptConverter.setSupportedMediaTypes(Arrays.asList(
                MediaType.APPLICATION_JSON,
                MediaType.valueOf("application/json;charset=UTF-8"),
                MediaType.valueOf("application/javascript"),
                MediaType.valueOf("application/javascript;charset=UTF-8"),
                MediaType.valueOf("text/javascript"),
                MediaType.valueOf("text/javascript;charset=UTF-8")
        ));
        
        converters.add(0, javascriptConverter); // 添加到首位，优先使用
        
        // 保持默认的转换器
        WebMvcConfigurer.super.configureMessageConverters(converters);
    }
}
