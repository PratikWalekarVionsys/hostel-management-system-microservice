package com.hms.room.dto;

import com.hms.room.entity.BedStatus;
import java.time.Instant;

public record BedResponse(
    Long id,
    String bedNumber,
    BedStatus status,
    Long studentId,
    String studentEmail,
    Instant allocatedAt
) {
}
