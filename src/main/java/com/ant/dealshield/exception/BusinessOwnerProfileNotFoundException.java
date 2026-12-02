package com.ant.dealshield.exception;

public class BusinessOwnerProfileNotFoundException extends RuntimeException {

    public BusinessOwnerProfileNotFoundException() {
        super("Business-owner profile not found");
    }
}
