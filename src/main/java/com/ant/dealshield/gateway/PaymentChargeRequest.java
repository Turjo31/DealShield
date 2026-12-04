package com.ant.dealshield.gateway;

import com.ant.dealshield.enums.PaymentMethod;
import java.math.BigDecimal;

public record PaymentChargeRequest(
        PaymentMethod paymentMethod,
        String sandboxToken,
        BigDecimal amount,
        String currency,
        String idempotencyKey) {

    @Override
    public String toString() {
        return "PaymentChargeRequest[paymentMethod="
                + paymentMethod
                + ", sandboxToken=[REDACTED], amount="
                + amount
                + ", currency="
                + currency
                + ", idempotencyKey=[REDACTED]]";
    }
}
