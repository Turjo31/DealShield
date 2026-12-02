package com.ant.dealshield.exception;

public class CustomerProfileNotFoundException extends RuntimeException {

    public CustomerProfileNotFoundException() {
        super("Customer profile not found");
    }
}
