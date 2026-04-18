package com.campusbadminton.booking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.check-in")
public record CheckInProperties(
        long tokenExpireSeconds
) {
}
