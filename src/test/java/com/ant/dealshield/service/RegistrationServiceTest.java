package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class RegistrationServiceTest {

    @Test
    void registerSavesUserWithEncodedPasswordAndCustomerRole() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        RegistrationService registrationService = new RegistrationService(
                userRepository, passwordEncoder, paymentRequestService);
        RegistrationRequest request =
                new RegistrationRequest("Ada", "Ada@Example.com", "plain-password");
        String encodedPassword = "$2a$encoded-password";

        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn(encodedPassword);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User savedUser = registrationService.register(request);

        assertEquals(request.name(), savedUser.getName());
        assertEquals("ada@example.com", savedUser.getEmail());
        assertEquals(Role.CUSTOMER, savedUser.getRole());
        assertEquals(encodedPassword, savedUser.getPassword());
        assertNotEquals(request.password(), savedUser.getPassword());
        verify(passwordEncoder).encode(request.password());
        verify(userRepository).existsByEmailIgnoreCase("ada@example.com");
        verify(userRepository).save(any(User.class));
        verify(paymentRequestService).attachPendingRequests(savedUser);
    }

    @Test
    void registerSavesUserWithEncodedPasswordAndBusinessOwnerRole() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        RegistrationService registrationService =
                new RegistrationService(userRepository, passwordEncoder, paymentRequestService);
        RegistrationRequest request = new RegistrationRequest(
                "Ada", "Ada@Example.com", "plain-password", Role.BUSINESS_OWNER);
        String encodedPassword = "$2a$encoded-password";

        when(userRepository.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn(encodedPassword);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User savedUser = registrationService.register(request);

        assertEquals(Role.BUSINESS_OWNER, savedUser.getRole());
        assertEquals(encodedPassword, savedUser.getPassword());
        assertNotEquals(request.password(), savedUser.getPassword());
        verify(passwordEncoder).encode(request.password());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerRejectsExistingEmailAndPerformsTimingEqualization() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        RegistrationService registrationService = new RegistrationService(
                userRepository, passwordEncoder, paymentRequestService);
        RegistrationRequest request = new RegistrationRequest("Ada", "ada@example.com", "plain-password");

        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class, () -> registrationService.register(request));

        verify(passwordEncoder).encode(request.password());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerTranslatesConcurrentUniqueEmailViolationToDuplicateException() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        RegistrationService registrationService =
                new RegistrationService(userRepository, passwordEncoder, paymentRequestService);
        RegistrationRequest request =
                new RegistrationRequest("Ada", "ada@example.com", "plain-password");

        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false, true);
        when(passwordEncoder.encode(request.password())).thenReturn("$2a$encoded-password");
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThrows(EmailAlreadyExistsException.class, () -> registrationService.register(request));

        verify(userRepository, times(2)).existsByEmailIgnoreCase(request.email());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerRethrowsUnrelatedIntegrityViolations() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        PaymentRequestService paymentRequestService = mock(PaymentRequestService.class);
        RegistrationService registrationService =
                new RegistrationService(userRepository, passwordEncoder, paymentRequestService);
        RegistrationRequest request =
                new RegistrationRequest("Ada", "ada@example.com", "plain-password");
        DataIntegrityViolationException failure =
                new DataIntegrityViolationException("unrelated integrity failure");

        when(userRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("$2a$encoded-password");
        when(userRepository.save(any(User.class))).thenThrow(failure);

        assertSame(failure, assertThrows(
                DataIntegrityViolationException.class,
                () -> registrationService.register(request)));
    }
}
