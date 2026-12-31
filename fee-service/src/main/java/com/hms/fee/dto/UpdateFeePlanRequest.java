package com.hms.fee.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateFeePlanRequest(
    @Size(max = 100)
    String name,

    @DecimalMin(value = "0.0", message = "Plan amount cannot be negative")
    BigDecimal basePrice,

    @DecimalMin(value = "0.0", message = "Discount cannot be negative")
    @DecimalMax(value = "100.0", message = "Discount cannot exceed 100%")
    BigDecimal discountPercent,

    @Size(max = 300)
    String description,

    Boolean active
) {
}
