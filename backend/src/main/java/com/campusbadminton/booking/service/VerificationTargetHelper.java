package com.campusbadminton.booking.service;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.model.enums.VerificationChannel;
import java.util.Locale;
import java.util.regex.Pattern;

public final class VerificationTargetHelper {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private VerificationTargetHelper() {
    }

    public static String normalizeTarget(VerificationChannel channel, String rawTarget) {
        String target = normalizeIdentifier(rawTarget);
        if (target == null || target.isBlank()) {
            throw new BusinessException("INVALID_TARGET", channel == VerificationChannel.PHONE ? "手机号不能为空" : "邮箱不能为空");
        }
        if (channel == VerificationChannel.PHONE && !PHONE_PATTERN.matcher(target).matches()) {
            throw new BusinessException("INVALID_PHONE", "手机号格式不正确");
        }
        if (channel == VerificationChannel.EMAIL && !EMAIL_PATTERN.matcher(target).matches()) {
            throw new BusinessException("INVALID_EMAIL", "邮箱格式不正确");
        }
        return target;
    }

    public static String normalizeIdentifier(String rawValue) {
        String value = trimToNull(rawValue);
        if (value == null) {
            return null;
        }
        return looksLikeEmail(value) ? value.toLowerCase(Locale.ROOT) : value;
    }

    public static String trimToNull(String rawValue) {
        if (rawValue == null) {
            return null;
        }
        String trimmed = rawValue.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean looksLikeEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value).matches();
    }
}
