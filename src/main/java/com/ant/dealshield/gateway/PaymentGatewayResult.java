package com.ant.dealshield.gateway;

import com.ant.dealshield.enums.TransactionStatus;

public record PaymentGatewayResult(
        TransactionStatus status, String providerReference, boolean simulated) {
}
