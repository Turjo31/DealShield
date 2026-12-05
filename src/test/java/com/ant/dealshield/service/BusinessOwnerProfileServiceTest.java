package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.BusinessOwnerProfileResponse;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.BusinessOwnerProfileNotFoundException;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.IncorrectCurrentPasswordException;
import com.ant.dealshield.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

class BusinessOwnerProfileServiceTest {

    @Test
    void getProfileReturnsUserForAuthenticatedSubject() {
        UserRepository userRepository = mock(UserRepository.class);
        BusinessOwnerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        User user = businessOwnerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        BusinessOwnerProfileResponse profile = service.getProfile("42");

        assertEquals(42L, profile.id());
        assertEquals("Ada", profile.name());
        assertEquals("ada@example.com", profile.email());
        assertEquals(Role.BUSINESS_OWNER, profile.role());
        assertEquals(user.getCreatedAt(), profile.createdAt());
        verify(userRepository).findById(42L);
    }

    @Test
    void updateProfileChangesOnlyNameAndSavesAuthenticatedUsersRecord() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        BusinessOwnerProfileService service = service(userRepository, passwordEncoder);
        User user = businessOwnerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        BusinessOwnerProfileResponse profile = service.updateProfile(
                "42", new UpdateBusinessOwnerProfileRequest("Ada Lovelace", "ADA@EXAMPLE.COM"));

        assertEquals("Ada Lovelace", profile.name());
        assertEquals("ada@example.com", profile.email());
        assertEquals("ada@example.com", user.getEmail());
        assertEquals("encoded-password", user.getPassword());
        assertEquals(Role.BUSINESS_OWNER, user.getRole());
        verify(userRepository).findById(42L);
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void updateProfileRejectsAnEmailAlreadyOwnedByAnotherUser() {
        UserRepository userRepository = mock(UserRepository.class);
        BusinessOwnerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        when(userRepository.findById(42L)).thenReturn(Optional.of(businessOwnerUser()));
        when(userRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> service.updateProfile(
                        "42",
                        new UpdateBusinessOwnerProfileRequest(
                                "Ada Lovelace", "taken@example.com")));
    }

    @Test
    void changePasswordVerifiesCurrentPasswordBeforeSavingEncodedPassword() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        BusinessOwnerProfileService service = service(userRepository, passwordEncoder);
        User user = businessOwnerUser();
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
        BusinessOwnerProfileService service = service(userRepository, passwordEncoder);
        when(userRepository.findById(42L)).thenReturn(Optional.of(businessOwnerUser()));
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
        BusinessOwnerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(
                BusinessOwnerProfileNotFoundException.class,
                () -> service.getProfile("42"));
    }

    @Test
    void rejectsProfileWhenDatabaseRoleNoLongerMatchesBusinessOwner() {
        UserRepository userRepository = mock(UserRepository.class);
        BusinessOwnerProfileService service = service(userRepository, mock(PasswordEncoder.class));
        User user = businessOwnerUser();
        user.setRole(Role.CUSTOMER);
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));

        assertThrows(AccessDeniedException.class, () -> service.getProfile("42"));
    }

    private User businessOwnerUser() {
        User user = new User();
        user.setId(42L);
        user.setName("Ada");
        user.setEmail("ada@example.com");
        user.setPassword("encoded-password");
        user.setRole(Role.BUSINESS_OWNER);
        user.setCreatedAt(LocalDateTime.parse("2026-01-01T10:00:00"));
        return user;
    }

    private BusinessOwnerProfileService service(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        return new BusinessOwnerProfileService(userRepository, passwordEncoder);
    }
}
