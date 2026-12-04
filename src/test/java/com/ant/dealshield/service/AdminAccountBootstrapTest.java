package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminAccountBootstrapTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void createsAdminFromConfiguredCredentials() throws Exception {
        when(userRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.empty());
        when(passwordEncoder.encode("secure-password")).thenReturn("hashed-password");
        AdminAccountBootstrap bootstrap =
                bootstrap("ADMIN@example.com", "secure-password");

        bootstrap.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User createdUser = userCaptor.getValue();
        assertEquals("admin@example.com", createdUser.getEmail());
        assertEquals("hashed-password", createdUser.getPassword());
        assertEquals(Role.ADMIN, createdUser.getRole());
    }

    @Test
    void doesNotPromoteAnExistingNonAdminAccount() {
        User existingUser = new User();
        existingUser.setRole(Role.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.of(existingUser));
        AdminAccountBootstrap bootstrap =
                bootstrap("admin@example.com", "secure-password");

        assertThrows(
                IllegalStateException.class,
                () -> bootstrap.run(new DefaultApplicationArguments(new String[0])));
    }

    private AdminAccountBootstrap bootstrap(String email, String password) {
        return new AdminAccountBootstrap(userRepository, passwordEncoder, email, password);
    }
}
