package com.ant.dealshield.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ant.dealshield.config.JwtConfiguration;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.InvalidJwtTokenException;
import com.ant.dealshield.service.AuthenticationResult;
import com.ant.dealshield.service.JwtTokenService;
import com.ant.dealshield.service.JwtValidationService;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

class JwtAuthenticationFilterTest {

    private static final String TOKEN = "valid.jwt.token";

    private JwtValidationService jwtValidationService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtValidationService = mock(JwtValidationService.class);
        filter = new JwtAuthenticationFilter(jwtValidationService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void missingAuthorizationHeaderContinuesWithoutValidating() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertSame(request, chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtValidationService);
    }

    @Test
    void validBearerTokenEstablishesAuthenticationFromValidatedClaims() throws Exception {
        MockHttpServletRequest request = requestWithAuthorization("Bearer " + TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        when(jwtValidationService.extractClaims(TOKEN))
                .thenReturn(Map.of("sub", "42", "role", "BUSINESS_OWNER"));

        filter.doFilter(request, response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(authentication.isAuthenticated());
        assertEquals("42", authentication.getPrincipal());
        assertEquals(1, authentication.getAuthorities().size());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_BUSINESS_OWNER")));
        assertSame(request, chain.getRequest());
        verify(jwtValidationService).extractClaims(TOKEN);
    }

    @Test
    void tokenGeneratedByJwtTokenServiceAuthenticatesThroughRealValidator() throws Exception {
        SecretKey key = new SecretKeySpec(
                Base64.getDecoder().decode("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="),
                "HmacSHA256");
        JwtConfiguration configuration = new JwtConfiguration();
        JwtTokenService jwtTokenService = new JwtTokenService(
                configuration.jwtEncoder(key), Duration.ofMinutes(15));
        JwtValidationService realValidationService =
                new JwtValidationService(configuration.jwtDecoder(key));
        JwtAuthenticationFilter realFilter =
                new JwtAuthenticationFilter(realValidationService);
        String token = jwtTokenService.generateToken(
                new AuthenticationResult(42L, "ada@example.com", Role.BUSINESS_OWNER));
        MockHttpServletRequest request = requestWithAuthorization("Bearer " + token);

        realFilter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(authentication.isAuthenticated());
        assertEquals("42", authentication.getName());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_BUSINESS_OWNER")));
    }

    @Test
    void invalidTokenContinuesWithoutAuthentication() throws Exception {
        MockHttpServletRequest request = requestWithAuthorization("Bearer " + TOKEN);
        when(jwtValidationService.extractClaims(TOKEN)).thenThrow(new InvalidJwtTokenException());

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(jwtValidationService).extractClaims(TOKEN);
    }

    @Test
    void expiredTokenContinuesWithoutAuthentication() throws Exception {
        SecretKey key = new SecretKeySpec(
                Base64.getDecoder().decode("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="),
                "HmacSHA256");
        JwtConfiguration configuration = new JwtConfiguration();
        JwtValidationService realValidationService =
                new JwtValidationService(configuration.jwtDecoder(key));
        JwtEncoder encoder = configuration.jwtEncoder(key);
        Instant now = Instant.now();
        String expiredToken = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(JwtConfiguration.SIGNING_ALGORITHM).build(),
                JwtClaimsSet.builder()
                        .subject("42")
                        .claim("role", "CUSTOMER")
                        .issuedAt(now.minus(Duration.ofMinutes(10)))
                        .expiresAt(now.minus(Duration.ofMinutes(5)))
                        .build())).getTokenValue();
        JwtAuthenticationFilter expiredTokenFilter =
                new JwtAuthenticationFilter(realValidationService);
        MockHttpServletRequest request = requestWithAuthorization("Bearer " + expiredToken);

        expiredTokenFilter.doFilter(
                request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void malformedAuthorizationHeaderDoesNotAttemptValidation() throws Exception {
        MockHttpServletRequest request = requestWithAuthorization("Bearer  " + TOKEN);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtValidationService);
    }

    @Test
    void existingAuthenticationIsNotReplacedOrRevalidated() throws Exception {
        Authentication existing = UsernamePasswordAuthenticationToken.authenticated(
                "existing-user", null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(existing);
        MockHttpServletRequest request = requestWithAuthorization("Bearer " + TOKEN);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertSame(existing, SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtValidationService);
    }

    private MockHttpServletRequest requestWithAuthorization(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorization);
        return request;
    }
}
