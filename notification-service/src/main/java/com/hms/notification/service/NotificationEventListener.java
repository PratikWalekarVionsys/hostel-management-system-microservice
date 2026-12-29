package com.hms.notification.service;

import com.hms.notification.dto.FeePaidEvent;
import com.hms.notification.dto.RoomAllocatedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final EmailNotificationService emailNotificationService;

    public NotificationEventListener(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @KafkaListener(
        topics = "hms.room.allocated",
        groupId = "notification-service-group",
        containerFactory = "roomAllocatedListenerFactory"
    )
    public void onRoomAllocated(RoomAllocatedEvent event) {
        emailNotificationService.handleRoomAllocated(event);
    }

    @KafkaListener(
        topics = "hms.fee.paid",
        groupId = "notification-service-group",
        containerFactory = "feePaidListenerFactory"
    )
    public void onFeePaid(FeePaidEvent event) {
        emailNotificationService.handleFeePaid(event);
    }
}
