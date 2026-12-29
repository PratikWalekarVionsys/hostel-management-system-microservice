package com.hms.fee.dto;

import com.hms.fee.entity.PaymentMethod;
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
    PaymentMethod paymentMethod,
    String transactionReference,
    Instant paidAt
) {
}
