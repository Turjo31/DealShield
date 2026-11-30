package com.ant.dealshield.service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private static final int MINIMUM_HMAC_KEY_BYTES = 32;

    private final String secretBase64;
    private final Duration expiration;
    private volatile JwtEncoder jwtEncoder;

    public JwtTokenService(
            @Value("${dealshield.jwt.secret-base64:}") String secretBase64,
            @Value("${dealshield.jwt.expiration:PT15M}") Duration expiration) {
        if (expiration == null || expiration.isZero() || expiration.isNegative()) {
            throw new IllegalArgumentException("JWT expiration must be a positive duration");
        }

        this.secretBase64 = secretBase64;
        this.expiration = expiration;
    }

    public String generateToken(AuthenticationResult authenticationResult) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(expiration);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(authenticationResult.userId().toString())
                .claim("role", authenticationResult.role().name())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder().encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private JwtEncoder jwtEncoder() {
        JwtEncoder encoder = jwtEncoder;
        if (encoder == null) {
            synchronized (this) {
                encoder = jwtEncoder;
                if (encoder == null) {
                    encoder = createJwtEncoder();
                    jwtEncoder = encoder;
                }
            }
        }
        return encoder;
    }

    private JwtEncoder createJwtEncoder() {
        if (secretBase64 == null || secretBase64.isBlank()) {
            throw new IllegalStateException("JWT signing key is not configured");
        }

        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secretBase64);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT signing key must be valid Base64", exception);
        }
        if (keyBytes.length < MINIMUM_HMAC_KEY_BYTES) {
            throw new IllegalStateException("JWT signing key must be at least 256 bits");
        }

        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }
}
