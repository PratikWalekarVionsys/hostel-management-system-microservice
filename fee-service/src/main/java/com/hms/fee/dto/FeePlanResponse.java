package com.hms.fee.dto;

import com.hms.fee.entity.PlanDuration;
import java.math.BigDecimal;
import java.time.Instant;

public record FeePlanResponse(
    Long id,
    String name,
    PlanDuration duration,
    Integer durationMonths,
    BigDecimal basePrice,
    BigDecimal discountPercent,
    BigDecimal discountAmount,
    BigDecimal finalPrice,
    String description,
    boolean active,
    Instant createdAt
) {
}
