package com.ant.dealshield.service;

import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.exception.InvalidCredentialsException;
import com.ant.dealshield.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthenticationService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyPasswordHash;

    public AuthenticationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public AuthenticationResult authenticate(LoginRequest request) {
        String normalizedEmail = EmailAddressNormalizer.normalize(request.email());
        Optional<User> userResult = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (userResult.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }
        User user = userResult.get();

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        return new AuthenticationResult(user.getId(), user.getEmail(), user.getRole());
    }
}
