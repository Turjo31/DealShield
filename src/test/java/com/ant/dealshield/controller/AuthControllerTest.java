package com.ant.dealshield.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.EmailAlreadyExistsException;
import com.ant.dealshield.exception.InvalidCredentialsException;
import com.ant.dealshield.service.AuthenticationResult;
import com.ant.dealshield.service.AuthenticationService;
import com.ant.dealshield.service.JwtTokenService;
import com.ant.dealshield.service.RegistrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AuthControllerTest {

    private RegistrationService registrationService;
    private AuthenticationService authenticationService;
    private JwtTokenService jwtTokenService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        registrationService = mock(RegistrationService.class);
        authenticationService = mock(AuthenticationService.class);
        jwtTokenService = mock(JwtTokenService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = standaloneSetup(new AuthController(
                        registrationService, authenticationService, jwtTokenService))
                .setValidator(validator)
                .build();
    }

    @Test
    void registerReturnsNeutralAcknowledgementWithoutExposingUserData() throws Exception {
        RegistrationRequest request = new RegistrationRequest(
                "Ada", "ada@example.com", "strong-password", Role.BUSINESS_OWNER);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password",
                                  "id": 99,
                                  "role": "BUSINESS_OWNER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Request processed. You can try signing in; if you already have an account, use your existing credentials."))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.id").doesNotExist());

        verify(registrationService).register(request);
    }

    @Test
    void registerDefaultsToCustomerWhenRoleIsOmitted() throws Exception {
        RegistrationRequest request =
                new RegistrationRequest("Ada", "ada@example.com", "strong-password");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Request processed. You can try signing in; if you already have an account, use your existing credentials."));

        verify(registrationService).register(request);
    }

    @Test
    void registerRejectsAdminRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(registrationService);
    }

    @Test
    void registerRejectsExplicitNullRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password",
                                  "role": null
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(registrationService);
    }

    @Test
    void loginReturnsTokenAndAuthenticatedUserDetails() throws Exception {
        LoginRequest request = new LoginRequest("ada@example.com", "strong-password");
        AuthenticationResult authenticationResult =
                new AuthenticationResult(42L, "ada@example.com", Role.BUSINESS_OWNER);
        when(authenticationService.authenticate(request)).thenReturn(authenticationResult);
        when(jwtTokenService.generateToken(authenticationResult)).thenReturn("signed.jwt.token");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "ada@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("BUSINESS_OWNER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(authenticationService).authenticate(request);
        verify(jwtTokenService).generateToken(authenticationResult);
    }

    @Test
    void loginReturnsUnauthorizedForInvalidCredentials() throws Exception {
        LoginRequest request = new LoginRequest("ada@example.com", "wrong-password");
        when(authenticationService.authenticate(request))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "ada@example.com",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));

        verifyNoInteractions(jwtTokenService);
    }

    @Test
    void loginReturnsBadRequestForInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "password": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors").isArray());

        verifyNoInteractions(authenticationService, jwtTokenService);
    }

    @Test
    void duplicateRegistrationDoesNotRevealWhetherEmailExists() throws Exception {
        RegistrationRequest request = new RegistrationRequest(
                "Ada", "ada@example.com", "strong-password");
        when(registrationService.register(request))
                .thenThrow(new EmailAlreadyExistsException("An account with this email already exists"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Request processed. You can try signing in; if you already have an account, use your existing credentials."))
                .andExpect(jsonPath("$.detail").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void loginReturnsSameGenericErrorForUnknownAccount() throws Exception {
        LoginRequest request = new LoginRequest("unknown@example.com", "strong-password");
        when(authenticationService.authenticate(request))
                .thenThrow(new InvalidCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "unknown@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Invalid email or password"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerReturnsBadRequestForInvalidInput() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " ",
                                  "email": "not-an-email",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors").isArray());

        verifyNoInteractions(registrationService);
    }

    @Test
    void registerReturnsBadRequestForMissingFields() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Request validation failed"));

        verifyNoInteractions(registrationService);
    }

    @Test
    void registerRejectsPasswordsBeyondBcryptByteLimit() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "%s"
                                }
                                """.formatted("x".repeat(73))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"));

        verifyNoInteractions(registrationService);
    }
}
