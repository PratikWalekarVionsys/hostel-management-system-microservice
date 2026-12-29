package com.hms.fee.dto;

import com.hms.fee.entity.FeeStatus;
import com.hms.fee.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record FeeInvoiceResponse(
    Long id,
    Long studentId,
    String studentEmail,
    Long roomId,
    String roomNumber,
    String bedNumber,
    String billingMonth,
    BigDecimal amount,
    Long planId,
    String planName,
    Integer durationMonths,
    BigDecimal discountPercent,
    BigDecimal discountAmount,
    LocalDate dueDate,
    FeeStatus status,
    Instant paidAt,
    PaymentMethod paymentMethod,
    String transactionReference,
    String notes,
    Instant createdAt
) {
}
