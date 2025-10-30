package com.example.shorturl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 短链接服务主应用类
 * Spring Boot应用程序入口
 */
@SpringBootApplication
public class ShortUrlServiceApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(ShortUrlServiceApplication.class, args);
    }
}