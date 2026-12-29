package com.hms.notification.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record FeePaidEvent(
    String eventId,
    Long invoiceId,
    Long studentId,
    String studentEmail,
    Long roomId,
    String roomNumber,
    String bedNumber,
    String billingMonth,
    BigDecimal amount,
    String paymentMethod,
    String transactionReference,
    Instant paidAt
) {
}
