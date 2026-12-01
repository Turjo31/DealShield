package com.ant.dealshield.service;

import com.ant.dealshield.dto.BusinessOwnerProfileResponse;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.BusinessOwnerProfileNotFoundException;
import com.ant.dealshield.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class BusinessOwnerProfileService {

    private final UserRepository userRepository;

    public BusinessOwnerProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public BusinessOwnerProfileResponse getProfile(String authenticatedSubject) {
        return toResponse(findUser(authenticatedSubject));
    }

    public BusinessOwnerProfileResponse updateProfile(
            String authenticatedSubject,
            UpdateBusinessOwnerProfileRequest request) {
        User user = findUser(authenticatedSubject);
        user.setName(request.name());
        return toResponse(userRepository.save(user));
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
