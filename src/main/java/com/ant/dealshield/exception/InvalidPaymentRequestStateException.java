package com.ant.dealshield.exception;

public class InvalidPaymentRequestStateException extends RuntimeException {

    public InvalidPaymentRequestStateException(String message) {
        super(message);
    }
}
