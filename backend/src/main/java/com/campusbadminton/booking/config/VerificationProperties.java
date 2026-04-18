package com.campusbadminton.booking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.verification")
public record VerificationProperties(
        long codeExpireSeconds,
        long sendCooldownSeconds,
        long dailyLimit
) {
}
