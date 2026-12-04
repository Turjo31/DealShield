package com.ant.dealshield.gateway;

import com.ant.dealshield.enums.TransactionStatus;
import java.util.UUID;

public class SandboxPaymentGateway implements PaymentGateway {

    @Override
    public PaymentGatewayResult charge(PaymentChargeRequest request) {
        return new PaymentGatewayResult(
                TransactionStatus.SUCCEEDED, "sandbox-" + UUID.randomUUID(), true);
    }
}
