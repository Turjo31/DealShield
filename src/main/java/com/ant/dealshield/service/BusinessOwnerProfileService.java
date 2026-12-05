package com.ant.dealshield.service;

import com.ant.dealshield.dto.BusinessOwnerProfileResponse;
import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.BusinessOwnerProfileNotFoundException;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.IncorrectCurrentPasswordException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class BusinessOwnerProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public BusinessOwnerProfileService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public BusinessOwnerProfileResponse getProfile(String authenticatedSubject) {
        return toResponse(findUser(authenticatedSubject));
    }

    public BusinessOwnerProfileResponse updateProfile(
            String authenticatedSubject,
            UpdateBusinessOwnerProfileRequest request) {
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
            throw new BusinessOwnerProfileNotFoundException();
        }

        try {
            long userId = Long.parseLong(authenticatedSubject);
            User user = userRepository.findById(userId)
                    .orElseThrow(BusinessOwnerProfileNotFoundException::new);
            if (user.getRole() != Role.BUSINESS_OWNER) {
                throw new AccessDeniedException("Profile access denied");
            }
            return user;
        } catch (NumberFormatException exception) {
            throw new BusinessOwnerProfileNotFoundException();
        }
    }

    private BusinessOwnerProfileResponse toResponse(User user) {
        return new BusinessOwnerProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCreatedAt());
    }
}
