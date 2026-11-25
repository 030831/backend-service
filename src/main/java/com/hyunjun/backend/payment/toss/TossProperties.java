package com.hyunjun.backend.payment.toss;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "toss")
public record TossProperties(
        String baseUrl, String secretKey, Duration connectTimeout, Duration readTimeout
) {

    @Override
    public String toString() {
        return "TossProperties[baseUrl=" + baseUrl + ", secretKey=***"
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" +
                readTimeout + "]";
    }
}