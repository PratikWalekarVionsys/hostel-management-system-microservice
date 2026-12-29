package com.hms.fee.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateFeeInvoiceRequest(
    @NotNull(message = "Student ID is required")
    Long studentId,

    @NotBlank(message = "Student email is required")
    @Email(message = "Invalid student email")
    String studentEmail,

    @NotNull(message = "Room ID is required")
    Long roomId,

    @NotBlank(message = "Room number is required")
    String roomNumber,

    @NotBlank(message = "Bed number is required")
    String bedNumber,

    @NotBlank(message = "Billing month is required")
    @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "Billing month must be in YYYY-MM format")
    String billingMonth,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Amount must be positive")
    BigDecimal amount,

    @NotNull(message = "Due date is required")
    LocalDate dueDate,

    @Size(max = 300)
    String notes
) {
}
