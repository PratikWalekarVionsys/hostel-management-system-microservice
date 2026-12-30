package com.hms.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.gateway.dto.ActivityLogEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class ActivityLogGlobalFilterTest {

    private ActivityLogPublisher publisher;
    private ActivityLogGlobalFilter filter;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        publisher = mock(ActivityLogPublisher.class);
        filter = new ActivityLogGlobalFilter(publisher);
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any(ServerWebExchange.class))).thenReturn(Mono.empty());
    }

    @Test
    void filter_shouldAddRequestIdAndPublishActivityEvent() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/rooms/1/beds/2/select")
                .header("X-User-Id", "7")
                .header("X-User-Email", "john@hms.com")
                .header("X-User-Role", "STUDENT")
                .build()
        );
        exchange.getResponse().setStatusCode(HttpStatus.OK);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-Id")).isNotBlank();

        ArgumentCaptor<ActivityLogEvent> captor = ArgumentCaptor.forClass(ActivityLogEvent.class);
        verify(publisher).publish(captor.capture());
        ActivityLogEvent event = captor.getValue();
        assertThat(event.method()).isEqualTo("POST");
        assertThat(event.path()).isEqualTo("/api/rooms/1/beds/2/select");
        assertThat(event.userEmail()).isEqualTo("john@hms.com");
        assertThat(event.userRole()).isEqualTo("STUDENT");
        assertThat(event.statusCode()).isEqualTo(200);
    }

    @Test
    void filter_shouldSkipHealthEndpoints() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/rooms/health").build()
        );

        filter.filter(exchange, chain).block();

        verify(publisher, never()).publish(any());
    }
}
