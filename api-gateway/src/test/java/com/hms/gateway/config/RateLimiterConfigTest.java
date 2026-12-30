package com.hms.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

class RateLimiterConfigTest {

    private KeyResolver keyResolver;

    @BeforeEach
    void setUp() {
        keyResolver = new RateLimiterConfig().userOrIpKeyResolver();
    }

    @Test
    void resolve_shouldUseUserId_whenAuthenticatedHeaderPresent() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/rooms")
                .header("X-User-Id", "42")
                .build()
        );

        String key = keyResolver.resolve(exchange).block();

        assertThat(key).isEqualTo("user:42");
    }

    @Test
    void resolve_shouldFallbackToForwardedIp_whenUnauthenticated() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/auth/login")
                .header("X-Forwarded-For", "203.0.113.10, 10.0.0.1")
                .build()
        );

        String key = keyResolver.resolve(exchange).block();

        assertThat(key).isEqualTo("ip:203.0.113.10");
    }

    @Test
    void resolve_shouldFallbackToRemoteAddress_whenNoHeaders() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/auth/login")
                .remoteAddress(new InetSocketAddress("192.168.1.50", 54321))
                .build()
        );

        String key = keyResolver.resolve(exchange).block();

        assertThat(key).isEqualTo("ip:192.168.1.50");
    }
}
