package com.ant.dealshield.service;

import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(RegistrationRequest request) {
        String normalizedEmail = EmailAddressNormalizer.normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            // Match the password-hashing cost of the successful registration path.
            passwordEncoder.encode(request.password());
            throw duplicateEmailException();
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role());

        try {
            return userRepository.save(user);
        } catch (DataIntegrityViolationException exception) {
            if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
                throw duplicateEmailException();
            }
            throw exception;
        }
    }

    private EmailAlreadyExistsException duplicateEmailException() {
        return new EmailAlreadyExistsException("Registration could not be completed");
    }
}
