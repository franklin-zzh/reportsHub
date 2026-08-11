package com.fmtsw.config;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import javax.sql.DataSource;

/**
 * 订单库只读数据源（MyBatis 独立 SqlSessionFactory）
 * <p>
 * 连接本地服务器 192.168.110.16:3306 的 patient_database，
 * 强制只读（defaultReadOnly=true），仅查询 samplelist 提供订单基础信息，绝不写入。
 * Mapper 接口位于 com.fmtsw.reportpush.ordermapper，XML 位于 classpath:mapper/order/*.xml。
 * </p>
 */
@Configuration
@MapperScan(basePackages = "com.fmtsw.reportpush.ordermapper",
        sqlSessionFactoryRef = "orderSqlSessionFactory",
        sqlSessionTemplateRef = "orderSqlSessionTemplate")
public class OrderDataSourceConfig {

    @Bean("orderDataSource")
    public DataSource orderDataSource(OrderDbProperties properties) {
        org.apache.tomcat.jdbc.pool.DataSource ds = new org.apache.tomcat.jdbc.pool.DataSource();
        ds.setDriverClassName(properties.getDriverClassName());
        ds.setUrl(properties.getUrl());
        ds.setUsername(properties.getUsername());
        ds.setPassword(properties.getPassword());
        // 强制只读：该库仅提供订单信息，任何写操作都应被拒绝
        ds.setDefaultReadOnly(true);
        ds.setDefaultAutoCommit(true);
        ds.setInitialSize(1);
        ds.setMinIdle(1);
        ds.setMaxIdle(5);
        ds.setMaxActive(10);
        ds.setTestWhileIdle(true);
        ds.setValidationQuery("SELECT 1");
        ds.setJdbcInterceptors(
                "org.apache.tomcat.jdbc.pool.interceptor.ConnectionState;"
                        + "org.apache.tomcat.jdbc.pool.interceptor.StatementFinalizer");
        return ds;
    }

    @Bean("orderSqlSessionFactory")
    public SqlSessionFactory orderSqlSessionFactory(@Qualifier("orderDataSource") DataSource dataSource) throws Exception {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setMapperLocations(
                new PathMatchingResourcePatternResolver().getResources("classpath:mapper/order/*.xml"));
        org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        factoryBean.setConfiguration(configuration);
        return factoryBean.getObject();
    }

    @Bean("orderSqlSessionTemplate")
    public SqlSessionTemplate orderSqlSessionTemplate(@Qualifier("orderSqlSessionFactory") SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory);
    }
}
