package com.hms.room.dto;

import jakarta.validation.constraints.Size;

public record ReviewRoomChangeRequest(
    @Size(max = 300, message = "Admin remarks cannot exceed 300 characters")
    String adminRemarks
) {
}
