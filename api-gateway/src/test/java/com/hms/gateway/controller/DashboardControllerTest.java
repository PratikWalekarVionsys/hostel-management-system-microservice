package com.hms.gateway.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.hms.gateway.filter.ActivityLogPublisher;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

class DashboardControllerTest {

    private static final String SECRET = "hms-super-secret-jwt-key-change-this-in-production-256bit";

    private DashboardController controller;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        ActivityLogPublisher publisher = mock(ActivityLogPublisher.class);
        controller = new DashboardController(WebClient.builder(), publisher, SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void adminDashboardRejectsMissingToken() {
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> controller.adminDashboard(null)
        );
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void adminDashboardRejectsStudentRole() {
        String token = "Bearer " + createToken("student@hms.com", "STUDENT");
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> controller.adminDashboard(token)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void wardenDashboardRejectsStudentRole() {
        String token = "Bearer " + createToken("student@hms.com", "STUDENT");
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> controller.wardenDashboard(token)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void studentDashboardRejectsWardenRole() {
        String token = "Bearer " + createToken("warden@hms.com", "WARDEN");
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> controller.studentDashboard(token)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    private String createToken(String email, String role) {
        return Jwts.builder()
            .subject(email)
            .claim("userId", 1L)
            .claim("role", role)
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60_000))
            .signWith(signingKey)
            .compact();
    }
}
