package com.campusbadminton.booking.security;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.JwtProperties;
import com.campusbadminton.booking.model.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = Keys.hmacShaKeyFor(jwtProperties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(AuthUser authUser) {
        Instant now = Instant.now();
        Instant expireAt = now.plusMillis(jwtProperties.expireMillis());
        return Jwts.builder()
                .subject(String.valueOf(authUser.id()))
                .claim("username", authUser.username())
                .claim("realName", authUser.realName())
                .claim("role", authUser.role().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expireAt))
                .signWith(secretKey)
                .compact();
    }

    public AuthUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token).getPayload();
            return new AuthUser(
                    Long.valueOf(claims.getSubject()),
                    claims.get("username", String.class),
                    claims.get("realName", String.class),
                    UserRole.valueOf(claims.get("role", String.class))
            );
        } catch (Exception ex) {
            throw new BusinessException("UNAUTHORIZED", "登录状态无效或已过期");
        }
    }
}
