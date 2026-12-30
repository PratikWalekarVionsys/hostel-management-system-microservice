package com.hms.notification.service;

import com.hms.notification.dto.ActivityLogEvent;
import com.hms.notification.entity.ActivityLog;
import com.hms.notification.repository.ActivityLogRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityLogListener {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogListener(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @KafkaListener(
        topics = "hms.activity.logs",
        groupId = "notification-service-group",
        containerFactory = "activityLogListenerFactory"
    )
    @Transactional
    public void onActivityLog(ActivityLogEvent event) {
        if (event == null || event.eventId() == null || activityLogRepository.existsByEventId(event.eventId())) {
            return;
        }

        ActivityLog log = new ActivityLog();
        log.setEventId(event.eventId());
        log.setRequestId(event.requestId());
        log.setUserId(event.userId());
        log.setUserEmail(event.userEmail());
        log.setUserRole(event.userRole());
        log.setMethod(event.method());
        log.setPath(event.path());
        log.setStatusCode(event.statusCode());
        log.setClientIp(event.clientIp());
        log.setDurationMs(event.durationMs());
        log.setTimestamp(event.timestamp());

        activityLogRepository.save(log);
    }
}
