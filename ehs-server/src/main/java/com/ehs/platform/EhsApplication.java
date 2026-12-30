package com.ehs.platform;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.ehs.platform.mapper")
public class EhsApplication {
    public static void main(String[] args) {
        SpringApplication.run(EhsApplication.class, args);
    }
}
