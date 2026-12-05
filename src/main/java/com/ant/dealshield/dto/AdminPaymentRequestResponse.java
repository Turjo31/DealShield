package com.ant.dealshield.dto;

import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminPaymentRequestResponse(
        Long id,
        String title,
        String description,
        BigDecimal amount,
        String currency,
        CommissionMode commissionMode,
        PaymentRequestStatus status,
        Long businessOwnerId,
        String businessOwnerName,
        String businessOwnerEmail,
        Long customerId,
        String customerName,
        String customerEmail,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
