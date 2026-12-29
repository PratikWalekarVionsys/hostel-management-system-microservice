package com.hms.room.dto;

import com.hms.room.entity.RoomStatus;
import com.hms.room.entity.RoomType;
import java.math.BigDecimal;
import java.util.List;

public record RoomDetailResponse(
    Long id,
    String hostelName,
    String block,
    Integer floor,
    String roomNumber,
    RoomType roomType,
    Integer capacity,
    Integer occupiedBeds,
    Integer availableBeds,
    BigDecimal monthlyFee,
    boolean hasAc,
    boolean hasAttachedBathroom,
    String description,
    RoomStatus status,
    List<BedResponse> beds
) {
}
