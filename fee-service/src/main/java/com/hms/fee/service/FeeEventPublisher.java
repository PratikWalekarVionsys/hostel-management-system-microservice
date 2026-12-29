package com.hms.fee.service;

import com.hms.fee.dto.FeePaidEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class FeeEventPublisher {

    public static final String TOPIC_FEE_PAID = "hms.fee.paid";
    private static final Logger log = LoggerFactory.getLogger(FeeEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public FeeEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishFeePaid(FeePaidEvent event) {
        try {
            kafkaTemplate.send(TOPIC_FEE_PAID, String.valueOf(event.studentId()), event);
            log.info("Published FeePaidEvent eventId={} for invoiceId={}", event.eventId(), event.invoiceId());
        } catch (Exception ex) {
            log.error("Failed to publish FeePaidEvent eventId={}: {}", event.eventId(), ex.getMessage());
        }
    }
}
