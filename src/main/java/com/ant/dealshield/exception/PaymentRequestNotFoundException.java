package com.ant.dealshield.exception;

public class PaymentRequestNotFoundException extends RuntimeException {

    public PaymentRequestNotFoundException() {
        super("Payment request not found");
    }

    public PaymentRequestNotFoundException(String message) {
        super(message);
    }
}
