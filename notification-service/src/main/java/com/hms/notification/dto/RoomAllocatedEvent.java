package com.hms.notification.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record RoomAllocatedEvent(
    String eventId,
    Long studentId,
    String studentEmail,
    Long roomId,
    String hostelName,
    String roomNumber,
    String bedNumber,
    BigDecimal monthlyFee,
    Instant allocatedAt
) {
}
