package com.simplewiki;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.simplewiki.mapper")
@SpringBootApplication
public class SimpleWikiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SimpleWikiApplication.class, args);
    }
}
