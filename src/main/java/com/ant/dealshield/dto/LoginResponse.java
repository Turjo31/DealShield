package com.ant.dealshield.dto;

import com.ant.dealshield.enums.Role;

public record LoginResponse(
        String accessToken,
        String tokenType,
        Long userId,
        String email,
        Role role) {
}
