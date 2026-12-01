package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.CustomerProfileResponse;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.CustomerProfileNotFoundException;
import com.ant.dealshield.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class CustomerProfileServiceTest {

    @Test
    void getProfileReturnsUserForAuthenticatedSubject() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = new CustomerProfileService(userRepository);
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
        CustomerProfileService service = new CustomerProfileService(userRepository);
        User user = customerUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        CustomerProfileResponse profile = service.updateProfile(
                "42", new UpdateCustomerProfileRequest("Ada Lovelace"));

        assertEquals("Ada Lovelace", profile.name());
        assertEquals("ada@example.com", user.getEmail());
        assertEquals("encoded-password", user.getPassword());
        assertEquals(Role.CUSTOMER, user.getRole());
        verify(userRepository).findById(42L);
        verify(userRepository).save(user);
    }

    @Test
    void missingProfileIsReportedWithoutSaving() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = new CustomerProfileService(userRepository);
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(CustomerProfileNotFoundException.class, () -> service.getProfile("42"));
    }

    @Test
    void rejectsProfileWhenDatabaseRoleNoLongerMatchesCustomer() {
        UserRepository userRepository = mock(UserRepository.class);
        CustomerProfileService service = new CustomerProfileService(userRepository);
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
}
