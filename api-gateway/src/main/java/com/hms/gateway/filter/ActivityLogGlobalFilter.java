package com.hms.gateway.filter;

import com.hms.gateway.dto.ActivityLogEvent;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class ActivityLogGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(ActivityLogGlobalFilter.class);
    private static final String REQUEST_ID_HEADER = "X-Request-Id";

    private final ActivityLogPublisher activityLogPublisher;

    public ActivityLogGlobalFilter(ActivityLogPublisher activityLogPublisher) {
        this.activityLogPublisher = activityLogPublisher;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (request.getMethod() == HttpMethod.OPTIONS || path.endsWith("/health")) {
            return chain.filter(exchange);
        }

        String existingRequestId = request.getHeaders().getFirst(REQUEST_ID_HEADER);
        String requestId = (existingRequestId != null && !existingRequestId.isBlank())
            ? existingRequestId
            : UUID.randomUUID().toString();

        long startNanos = System.nanoTime();
        ServerHttpRequest mutatedRequest = request.mutate()
            .header(REQUEST_ID_HEADER, requestId)
            .build();
        exchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, requestId);

        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();

        return chain.filter(mutatedExchange).doFinally(signalType -> {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            HttpStatusCode status = mutatedExchange.getResponse().getStatusCode();
            int statusCode = status != null ? status.value() : 200;

            String userId = mutatedRequest.getHeaders().getFirst("X-User-Id");
            String userEmail = mutatedRequest.getHeaders().getFirst("X-User-Email");
            String userRole = mutatedRequest.getHeaders().getFirst("X-User-Role");
            String method = request.getMethod() != null ? request.getMethod().name() : "UNKNOWN";
            String clientIp = resolveClientIp(request);

            log.info(
                "ACTIVITY requestId={} method={} path={} status={} user={} role={} ip={} durationMs={}",
                requestId, method, path, statusCode,
                userEmail != null ? userEmail : "anonymous",
                userRole != null ? userRole : "NONE",
                clientIp, durationMs
            );

            activityLogPublisher.publish(new ActivityLogEvent(
                UUID.randomUUID().toString(),
                requestId,
                userId,
                userEmail,
                userRole,
                method,
                path,
                statusCode,
                clientIp,
                durationMs,
                Instant.now()
            ));
        });
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private String resolveClientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        return remote != null && remote.getAddress() != null
            ? remote.getAddress().getHostAddress()
            : "unknown";
    }
}
