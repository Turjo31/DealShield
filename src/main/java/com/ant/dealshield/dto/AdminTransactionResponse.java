package com.ant.dealshield.dto;

import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminTransactionResponse(
        Long id,
        Long paymentRequestId,
        BigDecimal amount,
        BigDecimal commissionAmount,
        BigDecimal customerChargeAmount,
        BigDecimal ownerPayoutAmount,
        CommissionMode commissionMode,
        String currency,
        PaymentMethod paymentMethod,
        TransactionStatus status,
        boolean simulated,
        Long customerId,
        String customerEmail,
        Long businessOwnerId,
        String businessOwnerEmail,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
