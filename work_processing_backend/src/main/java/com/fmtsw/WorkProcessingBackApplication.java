package com.fmtsw;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.fmtsw.mapper")
public class WorkProcessingBackApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkProcessingBackApplication.class, args);
    }

}
