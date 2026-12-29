package com.hms.fee.dto;

import com.hms.fee.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PayFeeRequest(
    @NotNull(message = "Payment method is required")
    PaymentMethod paymentMethod,

    @Size(max = 100)
    String transactionReference,

    @Size(max = 300)
    String notes
) {
}
