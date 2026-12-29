package com.hms.room.dto;

import com.hms.room.entity.BedStatus;
import com.hms.room.entity.RoomType;
import java.math.BigDecimal;
import java.time.Instant;

public record MyBedResponse(
    Long roomId,
    String hostelName,
    String block,
    Integer floor,
    String roomNumber,
    RoomType roomType,
    BigDecimal monthlyFee,
    Long bedId,
    String bedNumber,
    BedStatus bedStatus,
    Instant allocatedAt
) {
}
