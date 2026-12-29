package com.hms.room.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateRoomChangeRequest(
    @NotNull(message = "Requested room ID is required")
    Long requestedRoomId,

    @NotNull(message = "Requested bed ID is required")
    Long requestedBedId,

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    String reason
) {
}
