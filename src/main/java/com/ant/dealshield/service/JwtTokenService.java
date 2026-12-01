package com.ant.dealshield.service;

import com.ant.dealshield.config.JwtConfiguration;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final Duration expiration;

    public JwtTokenService(
            @Lazy JwtEncoder jwtEncoder,
            @Value("${dealshield.jwt.expiration:PT15M}") Duration expiration) {
        if (expiration == null || expiration.isZero() || expiration.isNegative()) {
            throw new IllegalArgumentException("JWT expiration must be a positive duration");
        }

        this.jwtEncoder = jwtEncoder;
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
        JwsHeader header = JwsHeader.with(JwtConfiguration.SIGNING_ALGORITHM).build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
