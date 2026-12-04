package com.ant.dealshield.gateway;

import com.ant.dealshield.exception.PaymentGatewayUnavailableException;

public class DisabledPaymentGateway implements PaymentGateway {

    @Override
    public PaymentGatewayResult charge(PaymentChargeRequest request) {
        throw new PaymentGatewayUnavailableException(
                "Payment processing is disabled; enable sandbox mode to simulate payments");
    }
}
