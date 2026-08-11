package com.fmtsw.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 订单库（只读数据源）配置
 * <p>
 * 指向本地服务器 192.168.110.16:3306 的 patient_database（samplelist 表），
 * 仅用于提供订单基础信息（姓名/采样编码/机构/销售），本系统绝不写入该库。
 * </p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "business.order-db")
public class OrderDbProperties {

    /**
     * JDBC URL
     */
    private String url;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 驱动类
     */
    private String driverClassName = "com.mysql.cj.jdbc.Driver";
}
