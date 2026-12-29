package com.hms.notification.controller;

import com.hms.notification.entity.NotificationLog;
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

    public NotificationController(NotificationLogRepository logRepository) {
        this.logRepository = logRepository;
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

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("service", "notification-service", "status", "UP"));
    }
}
