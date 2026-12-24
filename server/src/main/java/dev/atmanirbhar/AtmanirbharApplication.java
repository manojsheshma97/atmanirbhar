package dev.atmanirbhar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AtmanirbharApplication {
    public static void main(String[] args) {
        SpringApplication.run(AtmanirbharApplication.class, args);
    }
}
