package com.caption.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** AI 容量指挥官业务后端入口（Java 21 虚拟线程）。 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class CaptionServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CaptionServerApplication.class, args);
    }
}
