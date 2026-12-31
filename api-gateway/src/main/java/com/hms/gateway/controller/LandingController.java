package com.hms.gateway.controller;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/landing")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class LandingController {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
        new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST_TYPE =
        new ParameterizedTypeReference<>() {};

    private final WebClient webClient;

    public LandingController(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    @GetMapping
    public Mono<Map<String, Object>> getLandingData() {
        Mono<Map<String, Object>> roomOverview = webClient.get()
            .uri("http://room-service/api/rooms/public-overview")
            .retrieve()
            .bodyToMono(MAP_TYPE)
            .timeout(Duration.ofSeconds(3))
            .onErrorReturn(Map.of());

        Mono<List<Map<String, Object>>> plans = webClient.get()
            .uri("http://fee-service/api/fees/plans/public")
            .retrieve()
            .bodyToMono(LIST_TYPE)
            .timeout(Duration.ofSeconds(3))
            .onErrorReturn(List.of());

        return Mono.zip(roomOverview, plans).map(tuple -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("rooms", tuple.getT1());
            result.put("plans", tuple.getT2());
            return result;
        });
    }
}
