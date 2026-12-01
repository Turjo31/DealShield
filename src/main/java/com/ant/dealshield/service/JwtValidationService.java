package com.ant.dealshield.service;

import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidJwtTokenException;
import java.time.Instant;
import java.util.Map;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

@Service
public class JwtValidationService {

    private final JwtDecoder jwtDecoder;

    public JwtValidationService(@Lazy JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
    }

    public boolean validateToken(String token) {
        try {
            decodeValidatedToken(token);
            return true;
        } catch (InvalidJwtTokenException exception) {
            return false;
        }
    }

    public String extractSubject(String token) {
        return decodeValidatedToken(token).getSubject();
    }

    public Role extractRole(String token) {
        String roleName = (String) decodeValidatedToken(token).getClaims().get("role");
        return Role.valueOf(roleName);
    }

    public Map<String, Object> extractClaims(String token) {
        return Map.copyOf(decodeValidatedToken(token).getClaims());
    }

    private Jwt decodeValidatedToken(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidJwtTokenException();
        }

        try {
            Jwt jwt = jwtDecoder.decode(token);
            validateRequiredClaims(jwt);
            return jwt;
        } catch (JwtException | IllegalArgumentException exception) {
            throw new InvalidJwtTokenException();
        }
    }

    private void validateRequiredClaims(Jwt jwt) {
        Object subject = jwt.getClaims().get("sub");
        Object role = jwt.getClaims().get("role");
        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();
        Instant now = Instant.now();

        if (!(subject instanceof String subjectValue) || subjectValue.isBlank()
                || !(role instanceof String roleValue) || roleValue.isBlank()
                || issuedAt == null || expiresAt == null
                || issuedAt.isAfter(now) || !expiresAt.isAfter(now)
                || !expiresAt.isAfter(issuedAt)) {
            throw new InvalidJwtTokenException();
        }

        try {
            Role.valueOf(roleValue);
        } catch (IllegalArgumentException exception) {
            throw new InvalidJwtTokenException();
        }
    }
}
