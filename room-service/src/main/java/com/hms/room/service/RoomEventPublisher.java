package com.hms.room.service;

import com.hms.room.dto.RoomAllocatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class RoomEventPublisher {

    public static final String TOPIC_ROOM_ALLOCATED = "hms.room.allocated";
    private static final Logger log = LoggerFactory.getLogger(RoomEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public RoomEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishRoomAllocated(RoomAllocatedEvent event) {
        try {
            kafkaTemplate.send(TOPIC_ROOM_ALLOCATED, String.valueOf(event.studentId()), event);
            log.info("Published RoomAllocatedEvent eventId={} for studentId={}", event.eventId(), event.studentId());
        } catch (Exception ex) {
            log.error("Failed to publish RoomAllocatedEvent eventId={}: {}", event.eventId(), ex.getMessage());
        }
    }
}
