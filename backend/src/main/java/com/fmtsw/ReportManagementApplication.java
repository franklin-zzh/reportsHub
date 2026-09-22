package com.fmtsw;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan(basePackages = {"com.fmtsw.mapper", "com.fmtsw.medreportsync.mapper", "com.fmtsw.reportpush.mapper", "com.fmtsw.reporthub.mapper"},
        sqlSessionFactoryRef = "primarySqlSessionFactory",
        sqlSessionTemplateRef = "primarySqlSessionTemplate")
public class ReportManagementApplication {

    public static void main(String[] args) {
        try {
            SpringApplication.run(ReportManagementApplication.class, args);
        } catch (Throwable e) {
            // 📢 强行抓取所有启动阶段的致命错误并打印
            System.err.println("============== 捕获到启动致命异常 ==============");
            e.printStackTrace();
            System.err.println("===============================================");
        }
    }

}
