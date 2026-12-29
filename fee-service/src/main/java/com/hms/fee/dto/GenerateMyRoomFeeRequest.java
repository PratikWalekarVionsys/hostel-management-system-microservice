package com.hms.fee.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record GenerateMyRoomFeeRequest(
    @NotBlank(message = "Billing month is required")
    @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "Billing month must be in YYYY-MM format")
    String billingMonth,

    Long planId
) {
}
