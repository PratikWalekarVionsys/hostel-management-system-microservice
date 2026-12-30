package com.hms.notification.controller;

import com.hms.notification.entity.ActivityLog;
import com.hms.notification.entity.NotificationLog;
import com.hms.notification.repository.ActivityLogRepository;
import com.hms.notification.repository.NotificationLogRepository;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationLogRepository logRepository;
    private final ActivityLogRepository activityLogRepository;

    public NotificationController(
        NotificationLogRepository logRepository,
        ActivityLogRepository activityLogRepository
    ) {
        this.logRepository = logRepository;
        this.activityLogRepository = activityLogRepository;
    }

    @GetMapping("/logs")
    public ResponseEntity<Page<NotificationLog>> getLogs(
        @RequestParam(required = false) String recipientEmail,
        @PageableDefault(size = 20) Pageable pageable
    ) {
        if (recipientEmail != null && !recipientEmail.isBlank()) {
            return ResponseEntity.ok(
                logRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail.trim(), pageable)
            );
        }
        return ResponseEntity.ok(logRepository.findAll(pageable));
    }

    @GetMapping("/activity-logs")
    public ResponseEntity<Page<ActivityLog>> getActivityLogs(
        @RequestParam(required = false) String userEmail,
        @RequestParam(required = false) String method,
        @PageableDefault(size = 20) Pageable pageable
    ) {
        String email = (userEmail == null || userEmail.isBlank()) ? null : userEmail.trim();
        String httpMethod = (method == null || method.isBlank()) ? null : method.trim();
        return ResponseEntity.ok(activityLogRepository.searchLogs(email, httpMethod, pageable));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "notification-service", "status", "UP"));
    }
}
