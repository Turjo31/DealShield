package com.ant.dealshield.service;

import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.CustomerProfileResponse;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.CustomerProfileNotFoundException;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.IncorrectCurrentPasswordException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CustomerProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerProfileService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public CustomerProfileResponse getProfile(String authenticatedSubject) {
        return toResponse(findUser(authenticatedSubject));
    }

    public CustomerProfileResponse updateProfile(
            String authenticatedSubject,
            UpdateCustomerProfileRequest request) {
        User user = findUser(authenticatedSubject);
        String normalizedEmail = EmailAddressNormalizer.normalize(request.email());
        if (!normalizedEmail.equalsIgnoreCase(user.getEmail())
                && userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException("Email address is already in use");
        }
        user.setName(request.name());
        user.setEmail(normalizedEmail);
        return toResponse(saveProfile(user));
    }

    public void changePassword(
            String authenticatedSubject,
            ChangePasswordRequest request) {
        User user = findUser(authenticatedSubject);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IncorrectCurrentPasswordException();
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    private User saveProfile(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (userRepository.existsByEmailIgnoreCase(user.getEmail())) {
                throw new EmailAlreadyExistsException("Email address is already in use");
            }
            throw exception;
        }
    }

    private User findUser(String authenticatedSubject) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new CustomerProfileNotFoundException();
        }

        try {
            long userId = Long.parseLong(authenticatedSubject);
            User user = userRepository.findById(userId)
                    .orElseThrow(CustomerProfileNotFoundException::new);
            if (user.getRole() != Role.CUSTOMER) {
                throw new AccessDeniedException("Profile access denied");
            }
            return user;
        } catch (NumberFormatException exception) {
            throw new CustomerProfileNotFoundException();
        }
    }

    private CustomerProfileResponse toResponse(User user) {
        return new CustomerProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt());
    }
}
