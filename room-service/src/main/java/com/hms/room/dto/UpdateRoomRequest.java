package com.hms.room.dto;

import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateRoomRequest(
    RoomType roomType,

    @DecimalMin(value = "0.0", inclusive = false, message = "Monthly fee must be positive")
    BigDecimal monthlyFee,

    Boolean hasAc,
    Boolean hasAttachedBathroom,

    @Size(max = 500)
    String description,

    RoomStatus status
) {
}
