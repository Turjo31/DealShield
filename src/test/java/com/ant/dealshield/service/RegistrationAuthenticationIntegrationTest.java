package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ant.dealshield.config.PasswordEncoderConfig;
import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidCredentialsException;
import com.ant.dealshield.repository.UserRepository;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

class RegistrationAuthenticationIntegrationTest {

    @Test
    void registrationAndLoginUseTheSameBcryptPasswordWithoutTrimmingWhitespace()
            throws Exception {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = new PasswordEncoderConfig().passwordEncoder();
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        AtomicReference<User> persistedUser = new AtomicReference<>();
        RegistrationService registrationService =
                new RegistrationService(userRepository, passwordEncoder, paymentRequestService);
        AuthenticationService authenticationService =
                new AuthenticationService(userRepository, passwordEncoder);
        String rawPassword = "  test-only-password  ";
        String registrationJson = """
                {
                  "name": "Turjo",
                  "email": "  Turjo@Gmail.com  ",
                  "password": "  test-only-password  ",
                  "role": "CUSTOMER"
                }
                """;

        when(userRepository.existsByEmailIgnoreCase("turjo@gmail.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(3L);
            persistedUser.set(user);
            return user;
        });
        when(userRepository.findByEmailIgnoreCase("turjo@gmail.com"))
                .thenAnswer(invocation -> Optional.ofNullable(persistedUser.get()));

        RegistrationRequest request = JsonMapper.builder()
                .build()
                .readValue(registrationJson, RegistrationRequest.class);
        User registeredUser = registrationService.register(request);

        assertEquals(rawPassword, request.password());
        assertEquals("turjo@gmail.com", registeredUser.getEmail());
        assertEquals(Role.CUSTOMER, registeredUser.getRole());
        assertFalse(
                registeredUser.getPassword().equals(rawPassword),
                "The stored password must not be plaintext.");
        assertTrue(
                passwordEncoder.matches(rawPassword, registeredUser.getPassword()),
                "The stored BCrypt password must match the unmodified registration password.");

        AuthenticationResult result = authenticationService.authenticate(
                new LoginRequest(" TURJO@GMAIL.COM ", rawPassword));
        assertEquals(3L, result.userId());
        assertEquals("turjo@gmail.com", result.email());
        assertEquals(Role.CUSTOMER, result.role());

        assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.authenticate(
                        new LoginRequest("turjo@gmail.com", rawPassword.trim())));
    }
}
