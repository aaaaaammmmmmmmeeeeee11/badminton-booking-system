package com.campusbadminton.booking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.mail.smtp")
public record AppMailProperties(
        String fromAddress,
        String fromName,
        String subjectPrefix
) {
}
