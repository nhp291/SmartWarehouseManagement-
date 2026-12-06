package com.iscms.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class IscmsBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(IscmsBackendApplication.class, args);
    }
}
