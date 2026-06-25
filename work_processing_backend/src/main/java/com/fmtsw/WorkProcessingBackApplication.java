package com.fmtsw;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.fmtsw.mapper")
public class WorkProcessingBackApplication {

    public static void main(String[] args) {
        try {
            SpringApplication.run(WorkProcessingBackApplication.class, args);
        } catch (Throwable e) {
            // 📢 强行抓取所有启动阶段的致命错误并打印
            System.err.println("============== 捕获到启动致命异常 ==============");
            e.printStackTrace();
            System.err.println("===============================================");
        }
    }

}
