package com.hms.room.dto;

import com.hms.room.entity.BedStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateBedStatusRequest(
    @NotNull(message = "Bed status is required")
    BedStatus status
) {
}
