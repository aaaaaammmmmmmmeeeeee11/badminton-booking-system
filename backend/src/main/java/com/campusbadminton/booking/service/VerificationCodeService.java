package com.campusbadminton.booking.service;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.VerificationProperties;
import com.campusbadminton.booking.model.enums.VerificationChannel;
import com.campusbadminton.booking.model.enums.VerificationScene;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

@Service
@RequiredArgsConstructor
public class VerificationCodeService {

    private final SecureRandom secureRandom = new SecureRandom();

    private final StringRedisTemplate stringRedisTemplate;
    private final VerificationRateLimitService verificationRateLimitService;
    private final VerificationProperties verificationProperties;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final ObjectMapper objectMapper;

    public void sendCode(VerificationScene scene, VerificationChannel channel, String target) {
        verificationRateLimitService.assertCanSend(scene, channel, target);

        String code = generateCode();
        if (channel == VerificationChannel.PHONE) {
            smsSender.sendVerificationCode(target, code);
        } else {
            emailSender.sendVerificationCode(target, code, verificationProperties.codeExpireSeconds());
            String payload = serialize(new VerificationCodeCacheValue(code, System.currentTimeMillis()));
            stringRedisTemplate.opsForValue().set(
                    buildCodeKey(scene, channel, target),
                    payload,
                    Duration.ofSeconds(verificationProperties.codeExpireSeconds())
            );
        }

        verificationRateLimitService.markSent(scene, channel, target);
    }

    public void validateAndConsume(VerificationScene scene, VerificationChannel channel, String target, String inputCode) {
        if (channel == VerificationChannel.PHONE) {
            validatePhoneCode(scene, target, inputCode);
            return;
        }

        String cacheValue = stringRedisTemplate.opsForValue().get(buildCodeKey(scene, channel, target));
        if (cacheValue == null) {
            throw new BusinessException("VERIFICATION_CODE_EXPIRED", "验证码不存在或已过期");
        }

        VerificationCodeCacheValue parsed = deserialize(cacheValue);
        if (!parsed.code().equals(inputCode)) {
            throw new BusinessException("VERIFICATION_CODE_INVALID", "验证码错误");
        }

        stringRedisTemplate.delete(buildCodeKey(scene, channel, target));
    }

    private void validatePhoneCode(VerificationScene scene, String target, String inputCode) {
        String consumeKey = buildPhoneConsumeKey(scene, target, inputCode);
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(consumeKey))) {
            throw new BusinessException("VERIFICATION_CODE_INVALID", "短信验证码已使用，请重新获取");
        }

        smsSender.validateVerificationCode(target, inputCode);
        stringRedisTemplate.opsForValue().set(
                consumeKey,
                "1",
                Duration.ofSeconds(verificationProperties.codeExpireSeconds())
        );
    }

    private String buildCodeKey(VerificationScene scene, VerificationChannel channel, String target) {
        return "auth:code:" + scene.name() + ":" + channel.name() + ":" + target;
    }

    private String buildPhoneConsumeKey(VerificationScene scene, String target, String inputCode) {
        String codeHash = DigestUtils.md5DigestAsHex(inputCode.getBytes(StandardCharsets.UTF_8));
        return "auth:phone-code:used:" + scene.name() + ":" + target + ":" + codeHash;
    }

    private String generateCode() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String serialize(VerificationCodeCacheValue value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("VERIFICATION_CODE_STORE_FAILED", "验证码处理失败，请稍后重试");
        }
    }

    private VerificationCodeCacheValue deserialize(String value) {
        try {
            return objectMapper.readValue(value, VerificationCodeCacheValue.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("VERIFICATION_CODE_INVALID", "验证码状态异常，请重新获取");
        }
    }

    private record VerificationCodeCacheValue(String code, long createdAt) {
    }
}
