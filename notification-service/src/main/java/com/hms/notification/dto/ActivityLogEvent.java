package com.hms.notification.dto;

import java.time.Instant;

public record ActivityLogEvent(
    String eventId,
    String requestId,
    String userId,
    String userEmail,
    String userRole,
    String method,
    String path,
    int statusCode,
    String clientIp,
    long durationMs,
    Instant timestamp
) {
}
