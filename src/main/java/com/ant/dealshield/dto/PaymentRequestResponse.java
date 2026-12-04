package com.ant.dealshield.dto;

import com.ant.dealshield.enums.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentRequestResponse(
        Long id,
        Long businessOwnerId,
        Long customerId,
        String title,
        String description,
        BigDecimal amount,
        String currency,
        PaymentRequestStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
