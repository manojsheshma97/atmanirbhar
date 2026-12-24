package dev.atmanirbhar;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(boolean testCodes, String adminPhone, boolean secureCookies, boolean sampleData,
                            int proxies) {
}
