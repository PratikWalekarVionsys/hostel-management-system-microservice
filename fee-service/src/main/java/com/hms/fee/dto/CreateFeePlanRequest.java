package com.hms.fee.dto;

import com.hms.fee.entity.PlanDuration;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CreateFeePlanRequest(
    @NotBlank(message = "Plan name is required")
    @Size(max = 100)
    String name,

    @NotNull(message = "Plan duration is required")
    PlanDuration duration,

    @DecimalMin(value = "0.0", message = "Plan amount cannot be negative")
    BigDecimal basePrice,

    @NotNull(message = "Discount percent is required")
    @DecimalMin(value = "0.0", message = "Discount cannot be negative")
    @DecimalMax(value = "100.0", message = "Discount cannot exceed 100%")
    BigDecimal discountPercent,

    @Size(max = 300)
    String description
) {
}
