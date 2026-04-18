package com.campusbadminton.booking.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.campusbadminton.booking.config.JwtProperties;
import com.campusbadminton.booking.model.enums.UserRole;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    @Test
    void shouldGenerateAndParseToken() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties("campus-badminton-booking-secret-key-for-jwt-demo-2026", 86400000));
        AuthUser user = new AuthUser(1L, "student01", "测试学生", UserRole.STUDENT);

        String token = provider.generateToken(user);
        AuthUser parsedUser = provider.parseToken(token);

        assertEquals(user.id(), parsedUser.id());
        assertEquals(user.username(), parsedUser.username());
        assertEquals(user.role(), parsedUser.role());
    }
}
