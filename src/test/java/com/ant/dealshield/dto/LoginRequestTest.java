package com.ant.dealshield.dto;

import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LoginRequestTest {

    @Test
    void acceptsValidEmailAndNonBlankPassword() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Set<ConstraintViolation<LoginRequest>> violations = factory.getValidator()
                    .validate(new LoginRequest("ada@example.com", "x"));

            assertTrue(violations.isEmpty());
        }
    }

    @Test
    void rejectsBlankPasswordAndInvalidEmail() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Set<ConstraintViolation<LoginRequest>> violations = factory.getValidator()
                    .validate(new LoginRequest("not-an-email", " "));

            assertTrue(violations.stream().anyMatch(violation ->
                    violation.getPropertyPath().toString().equals("email")
                            && violation.getMessage().equals("Email must be a valid email address")));
            assertTrue(violations.stream().anyMatch(violation ->
                    violation.getPropertyPath().toString().equals("password")
                            && violation.getMessage().equals("Password must not be blank")));
        }
    }

    @Test
    void rejectsBlankEmail() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Set<ConstraintViolation<LoginRequest>> violations = factory.getValidator()
                    .validate(new LoginRequest(" ", "password"));

            assertTrue(violations.stream().anyMatch(violation ->
                    violation.getPropertyPath().toString().equals("email")
                            && violation.getMessage().equals("Email must not be blank")));
        }
    }

    @Test
    void enforcesBcryptUtf8ByteLimit() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            assertTrue(validator.validate(
                    new LoginRequest("ada@example.com", "x".repeat(72))).isEmpty());
            Set<ConstraintViolation<LoginRequest>> violations = validator.validate(
                    new LoginRequest("ada@example.com", "\uD83D\uDD12".repeat(19)));

            assertTrue(violations.stream().anyMatch(violation ->
                    violation.getPropertyPath().toString().equals("password")
                            && violation.getMessage()
                                    .equals("Password must not exceed 72 UTF-8 bytes")));
        }
    }
}
