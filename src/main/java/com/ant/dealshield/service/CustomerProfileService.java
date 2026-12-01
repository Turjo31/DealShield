package com.ant.dealshield.service;

import com.ant.dealshield.dto.CustomerProfileResponse;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.CustomerProfileNotFoundException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class CustomerProfileService {

    private final UserRepository userRepository;

    public CustomerProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public CustomerProfileResponse getProfile(String authenticatedSubject) {
        return toResponse(findUser(authenticatedSubject));
    }

    public CustomerProfileResponse updateProfile(
            String authenticatedSubject,
            UpdateCustomerProfileRequest request) {
        User user = findUser(authenticatedSubject);
        user.setName(request.name());
        return toResponse(userRepository.save(user));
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
