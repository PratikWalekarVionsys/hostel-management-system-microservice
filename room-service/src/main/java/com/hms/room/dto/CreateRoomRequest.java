package com.hms.room.dto;

import com.hms.room.entity.RoomType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateRoomRequest(
    @NotBlank(message = "Hostel name is required")
    @Size(max = 100)
    String hostelName,

    @NotBlank(message = "Block is required")
    @Size(max = 50)
    String block,

    @NotNull(message = "Floor is required")
    @Min(value = 0, message = "Floor cannot be negative")
    Integer floor,

    @NotBlank(message = "Room number is required")
    @Size(max = 30)
    String roomNumber,

    @NotNull(message = "Room type is required")
    RoomType roomType,

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    @Max(value = 10, message = "Capacity cannot exceed 10")
    Integer capacity,

    @NotNull(message = "Monthly fee is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Monthly fee must be positive")
    BigDecimal monthlyFee,

    boolean hasAc,
    boolean hasAttachedBathroom,

    @Size(max = 500)
    String description
) {
}
