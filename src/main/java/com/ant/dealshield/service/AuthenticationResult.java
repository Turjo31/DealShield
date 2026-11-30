package com.ant.dealshield.service;

import com.ant.dealshield.enums.Role;

public record AuthenticationResult(Long userId, String email, Role role) {
}
