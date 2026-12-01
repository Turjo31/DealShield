package com.ant.dealshield.exception;

public class InvalidJwtTokenException extends RuntimeException {

    public InvalidJwtTokenException() {
        super("Invalid or expired JWT");
    }
}
