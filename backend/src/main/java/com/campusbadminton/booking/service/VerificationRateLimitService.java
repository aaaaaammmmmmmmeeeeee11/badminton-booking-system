package com.campusbadminton.booking.service;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.VerificationProperties;
import com.campusbadminton.booking.model.enums.VerificationChannel;
import com.campusbadminton.booking.model.enums.VerificationScene;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VerificationRateLimitService {

    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Shanghai");

    private final StringRedisTemplate stringRedisTemplate;
    private final VerificationProperties verificationProperties;

    public void assertCanSend(VerificationScene scene, VerificationChannel channel, String target) {
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(buildCooldownKey(scene, channel, target)))) {
            throw new BusinessException("VERIFICATION_CODE_COOLDOWN", "验证码发送过于频繁，请稍后再试");
        }

        String dailyLimitKey = buildDailyLimitKey(channel, target);
        String countValue = stringRedisTemplate.opsForValue().get(dailyLimitKey);
        long currentCount = countValue == null ? 0 : Long.parseLong(countValue);
        if (currentCount >= verificationProperties.dailyLimit()) {
            throw new BusinessException("VERIFICATION_CODE_DAILY_LIMIT", "今日验证码发送次数已达上限，请明天再试");
        }
    }

    public void markSent(VerificationScene scene, VerificationChannel channel, String target) {
        stringRedisTemplate.opsForValue().set(
                buildCooldownKey(scene, channel, target),
                "1",
                Duration.ofSeconds(verificationProperties.sendCooldownSeconds())
        );

        String dailyLimitKey = buildDailyLimitKey(channel, target);
        Long count = stringRedisTemplate.opsForValue().increment(dailyLimitKey);
        if (Objects.equals(count, 1L)) {
            stringRedisTemplate.expire(dailyLimitKey, Duration.ofDays(2));
        }
    }

    private String buildCooldownKey(VerificationScene scene, VerificationChannel channel, String target) {
        return "auth:cooldown:" + scene.name() + ":" + channel.name() + ":" + target;
    }

    private String buildDailyLimitKey(VerificationChannel channel, String target) {
        return "auth:daily-limit:" + LocalDate.now(ZONE_ID) + ":" + channel.name() + ":" + target;
    }
}
