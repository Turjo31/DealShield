package com.ant.dealshield.config;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ant.dealshield.controller.AuthController;
import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.security.JwtAuthenticationFilter;
import com.ant.dealshield.service.AuthenticationResult;
import com.ant.dealshield.service.AuthenticationService;
import com.ant.dealshield.service.JwtTokenService;
import com.ant.dealshield.service.JwtValidationService;
import com.ant.dealshield.service.RegistrationService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = SecurityConfigurationTest.TestConfiguration.class)
@WebAppConfiguration
class SecurityConfigurationTest {

    private static final String VALID_TOKEN = "valid.jwt.token";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FilterChainProxy filterChainProxy;

    private MockMvc mockMvc;

    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private JwtValidationService jwtValidationService;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void registrationIsPublicAndDoesNotRequireCsrfToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada",
                                  "email": "ada@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isCreated());

        verify(registrationService).register(
                new RegistrationRequest(
                        "Ada", "ada@example.com", "strong-password"));
    }

    @Test
    void loginIsPublicAndDoesNotRequireCsrfToken() throws Exception {
        AuthenticationResult result =
                new AuthenticationResult(42L, "ada@example.com", Role.CUSTOMER);
        when(authenticationService.authenticate(
                        new LoginRequest("ada@example.com", "strong-password")))
                .thenReturn(result);
        when(jwtTokenService.generateToken(result)).thenReturn(VALID_TOKEN);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "ada@example.com",
                                  "password": "strong-password"
                                }
                                """))
                .andExpect(status().isOk());

        verify(authenticationService).authenticate(
                new LoginRequest("ada@example.com", "strong-password"));
    }

    @Test
    void protectedEndpointRejectsUnauthenticatedRequestWithUnauthorized() throws Exception {
        mockMvc.perform(get("/api/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(result -> assertNull(result.getResponse().getHeader("Location")));
    }

    @Test
    void customerRoleCanAccessCustomerEndpointWithoutCreatingSession() throws Exception {
        when(jwtValidationService.extractClaims(VALID_TOKEN))
                .thenReturn(Map.of("sub", "42", "role", "CUSTOMER"));

        MvcResult result = mockMvc.perform(get("/api/customer/probe")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string("42"))
                .andReturn();

        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void businessOwnerRoleCanAccessBusinessOwnerEndpoint() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);

        mockMvc.perform(get("/api/business-owner/probe")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string("42"));
    }

    @Test
    void customerRoleCannotAccessBusinessOwnerEndpoint() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);

        mockMvc.perform(get("/api/business-owner/probe")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void businessOwnerRoleCannotAccessCustomerEndpoint() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);

        mockMvc.perform(get("/api/customer/probe")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleSpecificEndpointsRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/customer/probe"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/business-owner/probe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtFilterRunsBeforeAuthorizationAndCsrfFilterIsAbsent() {
        List<?> filters = filterChainProxy.getFilters("/api/protected");
        int jwtFilterIndex = indexOfFilter(filters, JwtAuthenticationFilter.class);
        int authorizationFilterIndex = indexOfFilter(filters, AuthorizationFilter.class);

        assertTrue(jwtFilterIndex >= 0);
        assertTrue(authorizationFilterIndex > jwtFilterIndex);
        assertTrue(indexOfFilter(filters, CsrfFilter.class) < 0);
    }

    private int indexOfFilter(List<?> filters, Class<?> filterType) {
        for (int index = 0; index < filters.size(); index++) {
            if (filterType.isInstance(filters.get(index))) {
                return index;
            }
        }
        return -1;
    }

    private void whenJwtHasRole(Role role) {
        when(jwtValidationService.extractClaims(VALID_TOKEN))
                .thenReturn(Map.of("sub", "42", "role", role.name()));
    }

    @Configuration
    @EnableWebMvc
    @Import({
        SecurityConfiguration.class,
        AuthController.class,
        ProtectedTestController.class
    })
    static class TestConfiguration {
    }

    @RestController
    static class ProtectedTestController {

        @GetMapping({
            "/api/customer/probe",
            "/api/business-owner/probe"
        })
        String protectedEndpoint(Authentication authentication) {
            return authentication.getName();
        }
    }
}
