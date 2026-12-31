package com.hms.gateway.controller;

import com.hms.gateway.dto.LiveEvent;
import com.hms.gateway.service.LiveEventHub;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/events")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class LiveEventController {

    private final LiveEventHub liveEventHub;
    private final SecretKey signingKey;

    public LiveEventController(
        LiveEventHub liveEventHub,
        @Value("${jwt.secret}") String secret
    ) {
        this.liveEventHub = liveEventHub;
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<LiveEvent>> streamEvents(
        @RequestParam(value = "token", required = false) String tokenParam,
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Claims claims = parseToken(tokenParam, authHeader);
        String email = claims.getSubject();
        String role = claims.get("role", String.class);

        ServerSentEvent<LiveEvent> initial = ServerSentEvent.<LiveEvent>builder()
            .event("connected")
            .data(new LiveEvent("SYSTEM", "CONNECTED", email, null, Instant.now()))
            .build();

        Flux<ServerSentEvent<LiveEvent>> updates = liveEventHub.stream()
            .filter(event -> isVisibleToUser(event, role, email))
            .map(event -> ServerSentEvent.<LiveEvent>builder()
                .event("hms-update")
                .data(event)
                .build());

        Flux<ServerSentEvent<LiveEvent>> heartbeat = Flux.interval(Duration.ofSeconds(25))
            .map(tick -> ServerSentEvent.<LiveEvent>builder()
                .event("ping")
                .data(new LiveEvent("SYSTEM", "PING", null, null, Instant.now()))
                .build());

        return Flux.concat(Flux.just(initial), Flux.merge(updates, heartbeat));
    }

    private boolean isVisibleToUser(LiveEvent event, String role, String email) {
        if ("ADMIN".equals(role) || "WARDEN".equals(role)) {
            return true;
        }
        if ("ROOM".equals(event.domain())) {
            return true;
        }
        return event.targetUserEmail() == null || event.targetUserEmail().equalsIgnoreCase(email);
    }

    private Claims parseToken(String tokenParam, String authHeader) {
        String raw = null;
        if (tokenParam != null && !tokenParam.isBlank()) {
            raw = tokenParam.trim();
        } else if (authHeader != null && authHeader.startsWith("Bearer ")) {
            raw = authHeader.substring(7).trim();
        }
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing JWT token");
        }
        try {
            return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(raw)
                .getPayload();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired JWT token");
        }
    }
}
