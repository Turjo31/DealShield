package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidCredentialsException;
import com.ant.dealshield.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthenticationServiceTest {

    @Test
    void authenticateReturnsPasswordFreeResultForValidCredentials() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthenticationService authenticationService =
                new AuthenticationService(userRepository, passwordEncoder);
        LoginRequest request = new LoginRequest("ADA@EXAMPLE.COM", "plain-password");
        User user = userWithPassword("bcrypt-hash");

        when(userRepository.findByEmailIgnoreCase("ada@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(true);

        AuthenticationResult result = authenticationService.authenticate(request);

        assertEquals(new AuthenticationResult(42L, "ada@example.com", Role.CUSTOMER), result);
        verify(passwordEncoder).matches(request.password(), user.getPassword());
    }

    @Test
    void authenticateRejectsIncorrectPasswordWithGenericMessage() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthenticationService authenticationService =
                new AuthenticationService(userRepository, passwordEncoder);
        LoginRequest request = new LoginRequest("ada@example.com", "wrong-password");
        User user = userWithPassword("bcrypt-hash");

        when(userRepository.findByEmailIgnoreCase(request.email()))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches(request.password(), user.getPassword())).thenReturn(false);

        InvalidCredentialsException exception = assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.authenticate(request));

        assertEquals("Invalid email or password", exception.getMessage());
        verify(passwordEncoder).matches(request.password(), user.getPassword());
    }

    @Test
    void authenticateRejectsUnknownEmailAfterDummyPasswordCheck() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("dummy-bcrypt-hash");
        AuthenticationService authenticationService =
                new AuthenticationService(userRepository, passwordEncoder);
        LoginRequest request = new LoginRequest("unknown@example.com", "plain-password");

        when(userRepository.findByEmailIgnoreCase(request.email())).thenReturn(Optional.empty());
        when(passwordEncoder.matches(request.password(), "dummy-bcrypt-hash")).thenReturn(false);

        InvalidCredentialsException exception = assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.authenticate(request));

        assertEquals("Invalid email or password", exception.getMessage());
        verify(passwordEncoder).matches(request.password(), "dummy-bcrypt-hash");
    }

    private User userWithPassword(String passwordHash) {
        User user = new User();
        user.setId(42L);
        user.setEmail("ada@example.com");
        user.setPassword(passwordHash);
        user.setRole(Role.CUSTOMER);
        return user;
    }
}
