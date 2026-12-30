package com.hms.student.dto;

import com.hms.student.entity.ResidenceStatus;
import java.time.Instant;

public record StudentChangedEvent(
    String eventId,
    String action,
    Long userId,
    String email,
    String fullName,
    String rollNumber,
    ResidenceStatus residenceStatus,
    Instant occurredAt
) {}
