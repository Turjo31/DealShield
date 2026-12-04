package com.ant.dealshield.dto;

import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        Long paymentRequestId,
        BigDecimal amount,
        String currency,
        PaymentMethod paymentMethod,
        String providerReference,
        boolean simulated,
        TransactionStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
