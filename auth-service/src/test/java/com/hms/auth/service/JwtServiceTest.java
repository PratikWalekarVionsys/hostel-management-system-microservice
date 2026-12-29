package com.hms.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hms.auth.entity.Role;
import com.hms.auth.entity.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "hms-super-secret-jwt-key-change-this-in-production-256bit";
    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 900_000L);
        user = new User("Alice Warden", "alice@hms.com", "encoded", Role.WARDEN);
        ReflectionTestUtils.setField(user, "id", 42L);
    }

    @Test
    void generateAccessToken_shouldContainExpectedClaims_andBeValid() {
        // Act
        String token = jwtService.generateAccessToken(user);

        // Assert
        assertThat(jwtService.isAccessTokenValid(token)).isTrue();
        Claims claims = jwtService.extractAllClaims(token);
        assertThat(claims.getSubject()).isEqualTo("alice@hms.com");
        assertThat(claims.get("userId", Long.class)).isEqualTo(42L);
        assertThat(claims.get("role", String.class)).isEqualTo("WARDEN");
        assertThat(claims.get("tokenType", String.class)).isEqualTo("ACCESS");
        assertThat(claims.getId()).isNotBlank();
    }

    @Test
    void isAccessTokenValid_shouldReturnFalse_whenTokenTampered() {
        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        assertThat(jwtService.isAccessTokenValid(tampered)).isFalse();
    }

    @Test
    void isAccessTokenValid_shouldReturnFalse_whenTokenExpired() {
        JwtService expiredJwtService = new JwtService(SECRET, -1_000L);
        String expiredToken = expiredJwtService.generateAccessToken(user);

        assertThat(jwtService.isAccessTokenValid(expiredToken)).isFalse();
    }
}
