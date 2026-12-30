package com.hms.student.service;

import com.hms.student.dto.StudentChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class StudentEventPublisher {

    public static final String TOPIC_STUDENT_EVENTS = "hms.student.events";
    private static final Logger log = LoggerFactory.getLogger(StudentEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public StudentEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(StudentChangedEvent event) {
        try {
            kafkaTemplate.send(TOPIC_STUDENT_EVENTS, String.valueOf(event.userId()), event);
        } catch (Exception ex) {
            log.warn("Failed to publish StudentChangedEvent action={} userId={}: {}",
                event.action(), event.userId(), ex.getMessage());
        }
    }
}
