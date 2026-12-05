package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.CustomerProfileResponse;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.CustomerProfileNotFoundException;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.IncorrectCurrentPasswordException;
import com.ant.dealshield.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

class CustomerProfileServiceTest {

    @Test
    void getProfileReturnsUserForAuthenticatedSubject() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        User user = customerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        CustomerProfileResponse profile = service.getProfile("42");

        assertEquals(42L, profile.id());
        assertEquals("Ada", profile.name());
        assertEquals("ada@example.com", profile.email());
        assertEquals(Role.CUSTOMER, profile.role());
        assertEquals(user.getCreatedAt(), profile.createdAt());
        verify(userRepository).findById(42L);
    }

    @Test
    void updateProfileChangesOnlyNameAndSavesAuthenticatedUsersRecord() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        CustomerProfileService service = service(userRepository, passwordEncoder);
        User user = customerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        CustomerProfileResponse profile = service.updateProfile(
                "42", new UpdateCustomerProfileRequest("Ada Lovelace", "ADA@EXAMPLE.COM"));

        assertEquals("Ada Lovelace", profile.name());
        assertEquals("ada@example.com", profile.email());
        assertEquals("ada@example.com", user.getEmail());
        assertEquals("encoded-password", user.getPassword());
        assertEquals(Role.CUSTOMER, user.getRole());
        verify(userRepository).findById(42L);
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void updateProfileRejectsAnEmailAlreadyOwnedByAnotherUser() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        when(userRepository.findById(42L)).thenReturn(Optional.of(customerUser()));
        when(userRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> service.updateProfile(
                        "42",
                        new UpdateCustomerProfileRequest("Ada Lovelace", "taken@example.com")));
    }

    @Test
    void changePasswordVerifiesCurrentPasswordBeforeSavingEncodedPassword() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        CustomerProfileService service = service(userRepository, passwordEncoder);
        User user = customerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-password", "encoded-password")).thenReturn(true);
        when(passwordEncoder.encode("new-password")).thenReturn("new-encoded-password");

        service.changePassword(
                "42", new ChangePasswordRequest("current-password", "new-password"));

        assertEquals("new-encoded-password", user.getPassword());
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordRejectsAnIncorrectCurrentPassword() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        CustomerProfileService service = service(userRepository, passwordEncoder);
        when(userRepository.findById(42L)).thenReturn(Optional.of(customerUser()));
        when(passwordEncoder.matches("wrong-password", "encoded-password")).thenReturn(false);

        assertThrows(
                IncorrectCurrentPasswordException.class,
                () -> service.changePassword(
                        "42", new ChangePasswordRequest("wrong-password", "new-password")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void missingProfileIsReportedWithoutSaving() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(CustomerProfileNotFoundException.class, () -> service.getProfile("42"));
    }

    @Test
    void rejectsProfileWhenDatabaseRoleNoLongerMatchesCustomer() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        User user = customerUser();
        user.setRole(Role.BUSINESS_OWNER);
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        assertThrows(AccessDeniedException.class, () -> service.getProfile("42"));
    }

    private User customerUser() {
        User user = new User();
        user.setId(42L);
        user.setName("Ada");
        user.setEmail("ada@example.com");
        user.setPassword("encoded-password");
        user.setRole(Role.CUSTOMER);
        user.setCreatedAt(LocalDateTime.parse("2026-01-01T10:00:00"));
        return user;
    }

    private CustomerProfileService service(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        return new CustomerProfileService(userRepository, passwordEncoder);
    }
}
