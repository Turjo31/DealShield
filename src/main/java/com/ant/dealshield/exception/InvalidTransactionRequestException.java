package com.ant.dealshield.exception;

public class InvalidTransactionRequestException extends RuntimeException {

    public InvalidTransactionRequestException(String message) {
        super(message);
    }
}
