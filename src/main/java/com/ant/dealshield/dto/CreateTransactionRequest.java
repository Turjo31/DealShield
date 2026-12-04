package com.ant.dealshield.dto;

import com.ant.dealshield.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateTransactionRequest(
        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,
        @NotBlank(message = "A synthetic sandbox token is required")
        @Pattern(
                regexp = "sandbox_test_[A-Za-z0-9_-]{1,96}",
                message = "Use a synthetic token beginning with sandbox_test_")
        String sandboxToken) {

    @Override
    public String toString() {
        return "CreateTransactionRequest[paymentMethod="
                + paymentMethod
                + ", sandboxToken=[REDACTED]]";
    }
}
