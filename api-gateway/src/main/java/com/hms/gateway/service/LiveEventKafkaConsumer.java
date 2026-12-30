package com.hms.gateway.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.gateway.dto.LiveEvent;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class LiveEventKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(LiveEventKafkaConsumer.class);

    private final LiveEventHub liveEventHub;
    private final ObjectMapper objectMapper;

    public LiveEventKafkaConsumer(LiveEventHub liveEventHub, ObjectMapper objectMapper) {
        this.liveEventHub = liveEventHub;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
        topics = { "hms.student.events", "hms.room.allocated", "hms.fee.paid" },
        groupId = "api-gateway-sse-group"
    )
    public void onKafkaEvent(
        String payload,
        @Header(KafkaHeaders.RECEIVED_TOPIC) String topic
    ) {
        try {
            JsonNode node = objectMapper.readTree(payload);
            String domain = resolveDomain(topic);
            String action = node.hasNonNull("action") ? node.get("action").asText() : topic;
            String email = node.hasNonNull("email")
                ? node.get("email").asText()
                : (node.hasNonNull("studentEmail") ? node.get("studentEmail").asText() : null);
            liveEventHub.publish(new LiveEvent(domain, action, email, null, Instant.now()));
        } catch (Exception ex) {
            log.debug("Failed to parse live Kafka event on topic {}: {}", topic, ex.getMessage());
        }
    }

    private String resolveDomain(String topic) {
        if ("hms.student.events".equals(topic)) return "STUDENT";
        if ("hms.room.allocated".equals(topic)) return "ROOM";
        if ("hms.fee.paid".equals(topic)) return "FEE";
        return "SYSTEM";
    }
}
