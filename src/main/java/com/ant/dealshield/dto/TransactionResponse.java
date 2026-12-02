package com.ant.dealshield.dto;

import com.ant.dealshield.enums.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        Long paymentRequestId,
        BigDecimal amount,
        String currency,
        TransactionStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
