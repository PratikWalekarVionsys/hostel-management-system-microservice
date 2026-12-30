package com.hms.gateway.service;

import com.hms.gateway.dto.LiveEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

@Component
public class LiveEventHub {

    private final Sinks.Many<LiveEvent> sink = Sinks.many().multicast().directBestEffort();

    public void publish(LiveEvent event) {
        if (event != null) {
            sink.tryEmitNext(event);
        }
    }

    public Flux<LiveEvent> stream() {
        return sink.asFlux();
    }
}
