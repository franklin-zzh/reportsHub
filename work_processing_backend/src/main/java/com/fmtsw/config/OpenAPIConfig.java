package com.fmtsw.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenAPIConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("医院报告对接系统 - 接口文档")
                        .version("1.0.0")
                        .description("用于医院 LIS 系统与我方云平台进行报告同步及状态回调的接口规范"));
    }
}