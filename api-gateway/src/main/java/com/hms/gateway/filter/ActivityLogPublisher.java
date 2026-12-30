package com.hms.gateway.filter;

import com.hms.gateway.dto.ActivityLogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class ActivityLogPublisher {

    public static final String TOPIC_ACTIVITY_LOGS = "hms.activity.logs";
    private static final Logger log = LoggerFactory.getLogger(ActivityLogPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ActivityLogPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(ActivityLogEvent event) {
        try {
            String key = event.userId() != null && !event.userId().isBlank()
                ? event.userId()
                : event.clientIp();
            kafkaTemplate.send(TOPIC_ACTIVITY_LOGS, key, event);
        } catch (Exception ex) {
            log.warn("Failed to publish ActivityLogEvent requestId={}: {}", event.requestId(), ex.getMessage());
        }
    }
}
