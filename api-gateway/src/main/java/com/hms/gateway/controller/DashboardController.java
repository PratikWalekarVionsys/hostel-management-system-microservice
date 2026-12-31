package com.hms.gateway.controller;

import com.hms.gateway.filter.ActivityLogPublisher;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class DashboardController {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
        new ParameterizedTypeReference<>() {};

    private final WebClient webClient;
    private final ActivityLogPublisher activityLogPublisher;
    private final SecretKey signingKey;

    public DashboardController(
        WebClient.Builder webClientBuilder,
        ActivityLogPublisher activityLogPublisher,
        @Value("${jwt.secret}") String secret
    ) {
        this.webClient = webClientBuilder.build();
        this.activityLogPublisher = activityLogPublisher;
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/admin")
    public Mono<Map<String, Object>> adminDashboard(
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Claims claims = parseAndRequireRole(authHeader, "ADMIN");
        return Mono.zip(
            fetchSummary("http://auth-service/api/auth/summary", authHeader),
            fetchSummary("http://student-service/api/students/summary", authHeader),
            fetchSummary("http://room-service/api/rooms/summary", authHeader),
            fetchSummary("http://fee-service/api/fees/summary", authHeader),
            fetchSummary("http://complaint-service/api/complaints/summary", authHeader)
        ).map(tuple -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("role", "ADMIN");
            result.put("email", claims.getSubject());
            result.put("users", tuple.getT1());
            result.put("students", tuple.getT2());
            result.put("rooms", tuple.getT3());
            result.put("fees", tuple.getT4());
            result.put("complaints", tuple.getT5());
            result.put("recentActivities", activityLogPublisher.getRecentActivities(12));
            return result;
        });
    }

    @GetMapping("/warden")
    public Mono<Map<String, Object>> wardenDashboard(
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Claims claims = parseAndRequireRole(authHeader, "WARDEN", "ADMIN");
        return Mono.zip(
            fetchSummary("http://student-service/api/students/summary", authHeader),
            fetchSummary("http://room-service/api/rooms/summary", authHeader),
            fetchSummary("http://fee-service/api/fees/summary", authHeader),
            fetchSummary("http://complaint-service/api/complaints/summary", authHeader)
        ).map(tuple -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("role", "WARDEN");
            result.put("email", claims.getSubject());
            result.put("students", tuple.getT1());
            result.put("rooms", tuple.getT2());
            result.put("fees", tuple.getT3());
            result.put("complaints", tuple.getT4());
            result.put("recentActivities", activityLogPublisher.getRecentActivities(12));
            return result;
        });
    }

    @GetMapping("/student")
    public Mono<Map<String, Object>> studentDashboard(
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader
    ) {
        Claims claims = parseAndRequireRole(authHeader, "STUDENT");
        String email = claims.getSubject();
        return Mono.zip(
            fetchSummary("http://room-service/api/rooms/my-summary", authHeader),
            fetchSummary("http://fee-service/api/fees/my-summary", authHeader),
            fetchSummary("http://complaint-service/api/complaints/my-summary", authHeader)
        ).map(tuple -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("role", "STUDENT");
            result.put("email", email);
            result.put("room", tuple.getT1());
            result.put("fees", tuple.getT2());
            result.put("complaints", tuple.getT3());
            result.put("recentActivities", activityLogPublisher.getRecentActivitiesForUser(email, 12));
            return result;
        });
    }

    private Mono<Map<String, Object>> fetchSummary(String url, String authHeader) {
        return webClient.get()
            .uri(url)
            .header(HttpHeaders.AUTHORIZATION, authHeader)
            .retrieve()
            .bodyToMono(MAP_TYPE)
            .timeout(Duration.ofSeconds(3))
            .onErrorReturn(Map.of());
    }

    private Claims parseAndRequireRole(String authHeader, String... allowedRoles) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }
        try {
            Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(authHeader.substring(7))
                .getPayload();
            String role = claims.get("role", String.class);
            for (String allowed : allowedRoles) {
                if (allowed.equals(role)) {
                    return claims;
                }
            }
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Insufficient permissions for dashboard");
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired JWT token");
        }
    }
}
