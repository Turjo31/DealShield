package com.ant.dealshield.gateway;

public interface PaymentGateway {

    PaymentGatewayResult charge(PaymentChargeRequest request);
}
