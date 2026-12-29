package com.hms.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class JwtAuthGlobalFilterTest {

    private static final String SECRET = "hms-super-secret-jwt-key-change-this-in-production-256bit";
    private JwtAuthGlobalFilter filter;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthGlobalFilter(SECRET);
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
    }

    @Test
    void filter_shouldAllowPublicStudentRegistrationAndLoginWithoutToken() {
        MockServerWebExchange loginExchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/auth/login").build()
        );
        MockServerWebExchange studentRegExchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/auth/register/student").build()
        );

        filter.filter(loginExchange, chain).block();
        filter.filter(studentRegExchange, chain).block();

        verify(chain).filter(loginExchange);
        verify(chain).filter(studentRegExchange);
    }

    @Test
    void filter_shouldReturn401_whenWardenRegistrationHasNoToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/auth/register/warden").build()
        );

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void filter_shouldReturn401_whenProtectedRouteHasNoToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/rooms").build()
        );

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void filter_shouldForwardWithUserHeaders_whenAccessTokenValid() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
            .subject("warden@hms.com")
            .claim("userId", 7L)
            .claim("role", "WARDEN")
            .claim("tokenType", "ACCESS")
            .expiration(new Date(System.currentTimeMillis() + 60_000))
            .signWith(key)
            .compact();

        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/rooms")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build()
        );

        filter.filter(exchange, chain).block();

        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        HttpHeaders forwardedHeaders = captor.getValue().getRequest().getHeaders();
        assertThat(forwardedHeaders.getFirst("X-User-Id")).isEqualTo("7");
        assertThat(forwardedHeaders.getFirst("X-User-Email")).isEqualTo("warden@hms.com");
        assertThat(forwardedHeaders.getFirst("X-User-Role")).isEqualTo("WARDEN");
    }
}
