package com.ant.dealshield.dto;

import com.ant.dealshield.enums.Role;
import java.time.LocalDateTime;

public record CustomerProfileResponse(
        Long id,
        String name,
        String email,
        Role role,
        LocalDateTime createdAt) {
}
