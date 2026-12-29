package com.hms.fee.dto;

import java.math.BigDecimal;

public record RoomBedClientResponse(
    Long roomId,
    String hostelName,
    String block,
    Integer floor,
    String roomNumber,
    String roomType,
    BigDecimal monthlyFee,
    Long bedId,
    String bedNumber,
    String bedStatus
) {
}
