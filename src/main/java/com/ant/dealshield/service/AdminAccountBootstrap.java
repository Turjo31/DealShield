package com.ant.dealshield.service;

import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminAccountBootstrap implements ApplicationRunner {

    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String configuredEmail;
    private final String configuredPassword;

    public AdminAccountBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${dealshield.admin.email:}") String configuredEmail,
            @Value("${dealshield.admin.password:}") String configuredPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.configuredEmail = configuredEmail;
        this.configuredPassword = configuredPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean hasEmail = configuredEmail != null && !configuredEmail.isBlank();
        boolean hasPassword = configuredPassword != null && !configuredPassword.isBlank();
        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword) {
            throw new IllegalStateException(
                    "Both DEALSHIELD_ADMIN_EMAIL and DEALSHIELD_ADMIN_PASSWORD are required");
        }
        validateConfiguredCredentials();

        String email = EmailAddressNormalizer.normalize(configuredEmail);
        User existingUser = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (existingUser != null) {
            if (existingUser.getRole() != Role.ADMIN) {
                throw new IllegalStateException(
                        "The configured admin email already belongs to a non-admin account");
            }
            return;
        }

        User admin = new User();
        admin.setName("DealShield Administrator");
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(configuredPassword));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
    }

    private void validateConfiguredCredentials() {
        if (configuredPassword.length() < MIN_PASSWORD_LENGTH
                || configuredPassword.getBytes(StandardCharsets.UTF_8).length
                        > MAX_BCRYPT_PASSWORD_BYTES) {
            throw new IllegalStateException(
                    "The configured admin password must be 8-72 UTF-8 bytes");
        }
    }
}
