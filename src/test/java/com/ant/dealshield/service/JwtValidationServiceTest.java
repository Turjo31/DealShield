package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ant.dealshield.config.JwtConfiguration;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidJwtTokenException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

class JwtValidationServiceTest {

    private static final String TEST_SECRET_BASE64 =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private final JwtConfiguration jwtConfiguration = new JwtConfiguration();
    private final SecretKey testKey = testKey(TEST_SECRET_BASE64);
    private final JwtValidationService jwtValidationService =
            new JwtValidationService(jwtConfiguration.jwtDecoder(testKey));

    @Test
    void validatesGeneratedTokenAndExtractsClaims() {
        JwtTokenService jwtTokenService = new JwtTokenService(
                jwtConfiguration.jwtEncoder(testKey), Duration.ofMinutes(15));
        AuthenticationResult authenticationResult =
                new AuthenticationResult(42L, "ada@example.com", Role.BUSINESS_OWNER);
        String token = jwtTokenService.generateToken(authenticationResult);

        assertTrue(jwtValidationService.validateToken(token));
        assertEquals("42", jwtValidationService.extractSubject(token));
        assertEquals(Role.BUSINESS_OWNER, jwtValidationService.extractRole(token));

        Map<String, Object> claims = jwtValidationService.extractClaims(token);
        assertEquals("42", claims.get("sub"));
        assertEquals("BUSINESS_OWNER", claims.get("role"));
    }

    @Test
    void rejectsExpiredTokens() {
        Instant now = Instant.now();
        String token = tokenWithClaims(
                jwtConfiguration.jwtEncoder(testKey),
                "42",
                "CUSTOMER",
                now.minus(Duration.ofMinutes(10)),
                now.minus(Duration.ofMinutes(5)));

        assertFalse(jwtValidationService.validateToken(token));
        assertThrows(InvalidJwtTokenException.class,
                () -> jwtValidationService.extractSubject(token));
    }

    @Test
    void rejectsInvalidSignatures() {
        SecretKey otherKey = testKey(Base64.getEncoder().encodeToString(new byte[32]));
        Instant now = Instant.now();
        String token = tokenWithClaims(
                jwtConfiguration.jwtEncoder(otherKey),
                "42",
                "CUSTOMER",
                now,
                now.plus(Duration.ofMinutes(15)));

        assertFalse(jwtValidationService.validateToken(token));
    }

    @Test
    void rejectsMalformedTokens() {
        assertFalse(jwtValidationService.validateToken("not-a-jwt"));
        assertFalse(jwtValidationService.validateToken(null));
        assertThrows(InvalidJwtTokenException.class,
                () -> jwtValidationService.extractClaims("not-a-jwt"));
    }

    @Test
    void acceptsAdminRoleClaim() {
        Instant now = Instant.now();
        String token = tokenWithClaims(
                jwtConfiguration.jwtEncoder(testKey),
                "42",
                "ADMIN",
                now,
                now.plus(Duration.ofMinutes(15)));

        assertTrue(jwtValidationService.validateToken(token));
        assertEquals(Role.ADMIN, jwtValidationService.extractRole(token));
    }

    @Test
    void rejectsTokensWithMissingOrInvalidRequiredClaims() {
        Instant now = Instant.now();
        JwtEncoder encoder = jwtConfiguration.jwtEncoder(testKey);

        String missingSubject = tokenWithClaims(
                encoder, null, "CUSTOMER", now, now.plus(Duration.ofMinutes(15)));
        String missingRole = tokenWithClaims(
                encoder, "42", null, now, now.plus(Duration.ofMinutes(15)));
        String invalidRole = tokenWithClaims(
                encoder, "42", "UNKNOWN", now, now.plus(Duration.ofMinutes(15)));
        String missingExpiration = tokenWithClaims(
                encoder, "42", "CUSTOMER", now, null);

        assertFalse(jwtValidationService.validateToken(missingSubject));
        assertFalse(jwtValidationService.validateToken(missingRole));
        assertFalse(jwtValidationService.validateToken(invalidRole));
        assertFalse(jwtValidationService.validateToken(missingExpiration));
    }

    private String tokenWithClaims(
            JwtEncoder encoder,
            String subject,
            String role,
            Instant issuedAt,
            Instant expiresAt) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuedAt(issuedAt);
        if (subject != null) {
            claims.subject(subject);
        }
        if (role != null) {
            claims.claim("role", role);
        }
        if (expiresAt != null) {
            claims.expiresAt(expiresAt);
        }

        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(JwtConfiguration.SIGNING_ALGORITHM).build(),
                claims.build())).getTokenValue();
    }

    private static SecretKey testKey(String secretBase64) {
        return new SecretKeySpec(Base64.getDecoder().decode(secretBase64), "HmacSHA256");
    }
}
