package com.campusbadminton.booking.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.sms.aliyun")
public record AliyunSmsProperties(
        String accessKeyId,
        String accessKeySecret,
        String signName,
        String templateCode,
        String schemeName,
        String templateParamJson,
        String countryCode,
        Integer codeLength,
        Integer validTimeSeconds,
        Integer intervalSeconds,
        Integer duplicatePolicy,
        Integer codeType,
        Boolean returnVerifyCode,
        Boolean autoRetry,
        String regionId,
        String endpoint
) {
}
