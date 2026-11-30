package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ant.dealshield.enums.Role;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class JwtTokenServiceTest {

    private static final String TEST_SECRET_BASE64 =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final AuthenticationResult AUTHENTICATION_RESULT =
            new AuthenticationResult(42L, "ada@example.com", Role.BUSINESS_OWNER);

    @Test
    void generateTokenCreatesSignedTokenWithExpectedClaimsAndExpiration() {
        JwtTokenService jwtTokenService = new JwtTokenService(
                TEST_SECRET_BASE64, Duration.ofMinutes(15));

        String token = jwtTokenService.generateToken(AUTHENTICATION_RESULT);
        Jwt decodedToken = decoder().decode(token);

        assertEquals("HS256", decodedToken.getHeaders().get("alg"));
        assertEquals("42", decodedToken.getSubject());
        assertEquals("BUSINESS_OWNER", decodedToken.getClaimAsString("role"));
        assertNotNull(decodedToken.getIssuedAt());
        assertNotNull(decodedToken.getExpiresAt());
        assertEquals(900, Duration.between(
                decodedToken.getIssuedAt(), decodedToken.getExpiresAt()).toSeconds());
        assertFalse(decodedToken.getClaims().containsKey("password"));
        assertFalse(decodedToken.getClaims().containsKey("passwordHash"));
        assertFalse(token.contains("plain-password"));
    }

    @Test
    void generateTokenRejectsMissingInvalidOrWeakSigningKeys() {
        assertThrows(IllegalStateException.class, () ->
                new JwtTokenService("", Duration.ofMinutes(15))
                        .generateToken(AUTHENTICATION_RESULT));
        assertThrows(IllegalStateException.class, () ->
                new JwtTokenService("not-base64!", Duration.ofMinutes(15))
                        .generateToken(AUTHENTICATION_RESULT));
        assertThrows(IllegalStateException.class, () ->
                new JwtTokenService(Base64.getEncoder().encodeToString(new byte[16]),
                        Duration.ofMinutes(15))
                        .generateToken(AUTHENTICATION_RESULT));
    }

    private JwtDecoder decoder() {
        byte[] keyBytes = Base64.getDecoder().decode(TEST_SECRET_BASE64);
        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
