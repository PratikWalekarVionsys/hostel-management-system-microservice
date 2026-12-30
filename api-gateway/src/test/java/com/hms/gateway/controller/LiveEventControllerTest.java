package com.hms.gateway.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hms.gateway.dto.LiveEvent;
import com.hms.gateway.service.LiveEventHub;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.Disposable;

class LiveEventControllerTest {

    private static final String SECRET = "hms-super-secret-jwt-key-change-this-in-production-256bit";

    private LiveEventHub hub;
    private LiveEventController controller;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        hub = new LiveEventHub();
        controller = new LiveEventController(hub, SECRET);
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void streamRejectsMissingToken() {
        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> controller.streamEvents(null, null)
        );
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void streamEmitsConnectedAndFilteredUpdates() {
        String token = createToken("admin@hms.com", "ADMIN");
        List<ServerSentEvent<LiveEvent>> received = new ArrayList<>();
        Disposable sub = controller.streamEvents(token, null)
            .take(2)
            .subscribe(received::add);

        hub.publish(new LiveEvent("STUDENT", "CHECKED_IN", "s1@hms.com", "/api/students/1/check-in", Instant.now()));
        sub.dispose();

        assertEquals(2, received.size());
        assertEquals("connected", received.get(0).event());
        assertEquals("hms-update", received.get(1).event());
        assertEquals("STUDENT", received.get(1).data().domain());
    }

    private String createToken(String email, String role) {
        return Jwts.builder()
            .subject(email)
            .claim("userId", 1L)
            .claim("role", role)
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + Duration.ofMinutes(1).toMillis()))
            .signWith(signingKey)
            .compact();
    }
}
