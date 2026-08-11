package com.fmtsw.config;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import javax.sql.DataSource;

/**
 * 主数据源 + 主 MyBatis 工厂显式声明（db_report_bridge，Tomcat 连接池）
 * <p>
 * 本工程新增了第二个数据源（订单库只读）与第二个 SqlSessionFactory，
 * 导致 Spring Boot 的 DataSource/MyBatis 自动配置整体退避，因此主数据源与主
 * SqlSessionFactory 都必须显式声明，并绑定全部主 Mapper（classpath:mapper/*.xml）。
 * </p>
 */
@Configuration
public class PrimaryDataSourceConfig {

    @Value("${mybatis.mapper-locations:classpath:mapper/*.xml}")
    private String mapperLocations;

    @Bean
    @Primary
    @ConfigurationProperties(prefix = "spring.datasource")
    public DataSource primaryDataSource() {
        return new org.apache.tomcat.jdbc.pool.DataSource();
    }

    @Bean
    public SqlSessionFactory primarySqlSessionFactory(
            @Qualifier("primaryDataSource") DataSource dataSource) throws Exception {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setTypeAliasesPackage("com.fmtsw.entity");
        factoryBean.setMapperLocations(resolveMapperLocations());

        org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        factoryBean.setConfiguration(configuration);
        return factoryBean.getObject();
    }

    @Bean
    public SqlSessionTemplate primarySqlSessionTemplate(
            @Qualifier("primarySqlSessionFactory") SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory);
    }

    private Resource[] resolveMapperLocations() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        String[] locations = mapperLocations == null ? new String[0] : mapperLocations.split(",");
        java.util.List<Resource> resources = new java.util.ArrayList<>();
        for (String location : locations) {
            String loc = location.trim();
            if (loc.isEmpty()) {
                continue;
            }
            for (Resource resource : resolver.getResources(loc)) {
                resources.add(resource);
            }
        }
        return resources.toArray(new Resource[0]);
    }
}
