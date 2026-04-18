package com.campusbadminton.booking.service;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.CheckInProperties;
import com.campusbadminton.booking.config.JwtProperties;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.security.AuthUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CheckInTokenService {

    private static final int GCM_TAG_LENGTH = 128;
    private static final int GCM_IV_LENGTH = 12;

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final CheckInProperties checkInProperties;
    private final JwtProperties jwtProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public GeneratedCheckInToken generateToken(BookingOrder bookingOrder) {
        invalidate(bookingOrder.getId());

        LocalDateTime allowedStartAt = calculateWindowStart(bookingOrder);
        LocalDateTime allowedEndAt = calculateWindowEnd(bookingOrder);
        CheckInTokenPayload payload = new CheckInTokenPayload(
                bookingOrder.getId(),
                bookingOrder.getBookingNo(),
                bookingOrder.getUserId(),
                allowedStartAt,
                allowedEndAt,
                System.currentTimeMillis()
        );

        String token = encrypt(payload);
        Duration ttl = calculateTtl(allowedEndAt);
        stringRedisTemplate.opsForValue().set(buildTokenKey(token), String.valueOf(bookingOrder.getId()), ttl);
        stringRedisTemplate.opsForValue().set(buildBookingKey(bookingOrder.getId()), token, ttl);
        return new GeneratedCheckInToken(token, ttl.getSeconds(), allowedStartAt, allowedEndAt);
    }

    public CheckInTokenPayload validateAndConsume(String token, AuthUser authUser) {
        CheckInTokenPayload payload = decrypt(token);

        String raw = stringRedisTemplate.opsForValue().get(buildTokenKey(token));
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("CHECK_IN_TOKEN_EXPIRED", "签到二维码已失效，请重新生成");
        }
        if (!String.valueOf(payload.bookingId()).equals(raw)) {
            throw new BusinessException("CHECK_IN_TOKEN_INVALID", "签到二维码状态异常，请重新生成");
        }
        if (!payload.userId().equals(authUser.id())) {
            throw new BusinessException("CHECK_IN_TOKEN_FORBIDDEN", "该签到二维码仅限预约本人扫码使用");
        }

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(payload.allowedStartAt()) || now.isAfter(payload.allowedEndAt())) {
            throw new BusinessException(
                    "INVALID_CHECK_IN_TIME",
                    "当前不在签到时间窗内，请在 "
                            + payload.allowedStartAt().toLocalTime().withSecond(0).withNano(0)
                            + " 到 "
                            + payload.allowedEndAt().toLocalTime().withSecond(0).withNano(0)
                            + " 之间扫码签到"
            );
        }

        stringRedisTemplate.delete(buildTokenKey(token));
        stringRedisTemplate.delete(buildBookingKey(payload.bookingId()));
        return payload;
    }

    public void invalidate(Long bookingId) {
        String bookingKey = buildBookingKey(bookingId);
        String token = stringRedisTemplate.opsForValue().get(bookingKey);
        if (token != null && !token.isBlank()) {
            stringRedisTemplate.delete(buildTokenKey(token));
            stringRedisTemplate.delete(bookingKey);
        }
    }

    private String encrypt(CheckInTokenPayload payload) {
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, buildSecretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));

            byte[] plainText = objectMapper.writeValueAsBytes(payload);
            byte[] cipherBytes = cipher.doFinal(plainText);
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.array());
        } catch (GeneralSecurityException | JsonProcessingException ex) {
            throw new BusinessException("CHECK_IN_TOKEN_STORE_FAILED", "签到二维码生成失败，请稍后重试");
        }
    }

    private CheckInTokenPayload decrypt(String token) {
        try {
            byte[] tokenBytes = Base64.getUrlDecoder().decode(token);
            if (tokenBytes.length <= GCM_IV_LENGTH) {
                throw new BusinessException("CHECK_IN_TOKEN_INVALID", "签到二维码内容无效，请重新生成");
            }

            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] cipherBytes = new byte[tokenBytes.length - GCM_IV_LENGTH];
            System.arraycopy(tokenBytes, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(tokenBytes, GCM_IV_LENGTH, cipherBytes, 0, cipherBytes.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, buildSecretKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
            byte[] plainText = cipher.doFinal(cipherBytes);
            return objectMapper.readValue(plainText, CheckInTokenPayload.class);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("CHECK_IN_TOKEN_INVALID", "签到二维码格式无效，请重新生成");
        } catch (BusinessException ex) {
            throw ex;
        } catch (GeneralSecurityException | IOException ex) {
            throw new BusinessException("CHECK_IN_TOKEN_INVALID", "签到二维码校验失败，请重新生成");
        }
    }

    private SecretKeySpec buildSecretKey() throws GeneralSecurityException {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(jwtProperties.secret().getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(digest, "AES");
    }

    private Duration calculateTtl(LocalDateTime allowedEndAt) {
        long minSeconds = Math.max(checkInProperties.tokenExpireSeconds(), 60);
        long untilWindowEnd = Math.max(Duration.between(LocalDateTime.now(), allowedEndAt).getSeconds(), 0);
        return Duration.ofSeconds(Math.max(minSeconds, untilWindowEnd + 60));
    }

    private LocalDateTime calculateWindowStart(BookingOrder bookingOrder) {
        return LocalDateTime.of(bookingOrder.getBookingDate(), bookingOrder.getStartTime().minusMinutes(30));
    }

    private LocalDateTime calculateWindowEnd(BookingOrder bookingOrder) {
        return LocalDateTime.of(bookingOrder.getBookingDate(), bookingOrder.getEndTime().plusMinutes(30));
    }

    private String buildTokenKey(String token) {
        return "booking:checkin:token:" + token;
    }

    private String buildBookingKey(Long bookingId) {
        return "booking:checkin:booking:" + bookingId;
    }

    public record GeneratedCheckInToken(
            String token,
            long expiresInSeconds,
            LocalDateTime allowedStartAt,
            LocalDateTime allowedEndAt
    ) {
    }

    public record CheckInTokenPayload(
            Long bookingId,
            String bookingNo,
            Long userId,
            LocalDateTime allowedStartAt,
            LocalDateTime allowedEndAt,
            long createdAt
    ) {
    }
}
