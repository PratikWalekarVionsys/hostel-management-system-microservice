package com.hms.room.dto;

import com.hms.room.entity.ChangeRequestStatus;
import java.time.Instant;

public record RoomChangeRequestResponse(
    Long id,
    Long studentId,
    String studentEmail,
    Long currentRoomId,
    String currentRoomNumber,
    Long currentBedId,
    String currentBedNumber,
    Long requestedRoomId,
    String requestedRoomNumber,
    Long requestedBedId,
    String requestedBedNumber,
    String reason,
    ChangeRequestStatus status,
    String adminRemarks,
    String reviewedByEmail,
    Instant reviewedAt,
    Instant createdAt
) {
}
