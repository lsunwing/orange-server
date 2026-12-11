package com.orange.server;

import com.orange.server.security.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(JwtProperties.class)
public class OrangeServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrangeServerApplication.class, args);
    }
}