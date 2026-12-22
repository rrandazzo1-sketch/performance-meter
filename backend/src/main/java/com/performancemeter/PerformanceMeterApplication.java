package com.performancemeter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PerformanceMeterApplication {

    public static void main(String[] args) {
        SpringApplication.run(PerformanceMeterApplication.class, args);
    }
}
