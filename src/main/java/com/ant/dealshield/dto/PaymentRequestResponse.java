package com.ant.dealshield.dto;

import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentRequestResponse(
        Long id,
        Long businessOwnerId,
        String businessOwnerName,
        String businessOwnerEmail,
        Long customerId,
        String customerEmail,
        String title,
        String description,
        BigDecimal amount,
        String currency,
        CommissionMode commissionMode,
        PaymentRequestStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
