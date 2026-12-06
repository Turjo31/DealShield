package com.ant.dealshield.config;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ant.dealshield.controller.AdminController;
import com.ant.dealshield.controller.AuthController;
import com.ant.dealshield.controller.BusinessOwnerProfileController;
import com.ant.dealshield.controller.CustomerProfileController;
import com.ant.dealshield.dto.AdminUserResponse;
import com.ant.dealshield.dto.BusinessOwnerProfileResponse;
import com.ant.dealshield.dto.ChangePasswordRequest;
import com.ant.dealshield.dto.CustomerProfileResponse;
import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.RegistrationRequest;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.exception.BusinessOwnerProfileNotFoundException;
import com.ant.dealshield.exception.CustomerProfileNotFoundException;
import com.ant.dealshield.security.JwtAuthenticationFilter;
import com.ant.dealshield.service.AuthenticationResult;
import com.ant.dealshield.service.AuthenticationService;
import com.ant.dealshield.service.AdminManagementService;
import com.ant.dealshield.service.BusinessOwnerProfileService;
import com.ant.dealshield.service.CustomerProfileService;
import com.ant.dealshield.service.JwtTokenService;
import com.ant.dealshield.service.JwtValidationService;
import com.ant.dealshield.service.RegistrationService;
import java.time.LocalDateTime;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.TestPropertySource;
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
@TestPropertySource(properties = {
    "dealshield.metrics.scrape-auth.enabled=true",
    "dealshield.metrics.scrape-auth.username=grafana-scraper",
    "dealshield.metrics.scrape-auth.password=test-scrape-password"
})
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
    private AdminManagementService adminManagementService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private JwtValidationService jwtValidationService;

    @MockitoBean
    private CustomerProfileService customerProfileService;

    @MockitoBean
    private BusinessOwnerProfileService businessOwnerProfileService;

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
                .andExpect(status().isOk());

        verify(registrationService).register(
                new RegistrationRequest(
                        "Ada", "ada@example.com", "strong-password"));
    }

    @Test
    void publicRegistrationRejectsAdminRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Admin",
                                  "email": "admin@example.com",
                                  "password": "strong-password",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(registrationService);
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
    void prometheusEndpointRequiresConfiguredBasicCredentials() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/prometheus")
                        .with(httpBasic("grafana-scraper", "test-scrape-password")))
                .andExpect(status().isNotFound());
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
    void adminCanAccessAdminUserEndpointWithoutExposingPassword() throws Exception {
        whenJwtHasRole(Role.ADMIN);
        when(adminManagementService.getUsers()).thenReturn(List.of(
                new AdminUserResponse(
                        42L,
                        "Ada",
                        "ada@example.com",
                        Role.CUSTOMER,
                        LocalDateTime.parse("2026-01-01T10:00:00"))));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ada@example.com"))
                .andExpect(jsonPath("$[0].password").doesNotExist());

        verify(adminManagementService).getUsers();
    }

    @Test
    void customerCannotAccessAdminUserEndpoint() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(adminManagementService);
    }

    @Test
    void roleSpecificEndpointsRejectUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/customer/probe"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/business-owner/probe"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCanRetrieveOwnProfileFromAuthenticatedSubject() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);
        when(customerProfileService.getProfile("42")).thenReturn(customerProfile("Ada"));

        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        verify(customerProfileService).getProfile("42");
    }

    @Test
    void customerCanUpdateProfileNameAndEmail() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);
        when(customerProfileService.updateProfile(
                        "42", new UpdateCustomerProfileRequest(
                                "Ada Lovelace", "updated@example.com")))
                .thenReturn(customerProfile("Ada Lovelace", "updated@example.com"));

        mockMvc.perform(put("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada Lovelace",
                                  "email": "updated@example.com",
                                  "id": 99,
                                  "password": "new-password",
                                  "role": "BUSINESS_OWNER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("updated@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        verify(customerProfileService).updateProfile(
                "42", new UpdateCustomerProfileRequest(
                        "Ada Lovelace", "updated@example.com"));
    }

    @Test
    void customerCanChangePasswordThroughOwnProfileEndpoint() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);

        mockMvc.perform(put("/api/customer/profile/password")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "current-password",
                                  "newPassword": "new-password"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(customerProfileService).changePassword(
                "42", new ChangePasswordRequest("current-password", "new-password"));
    }

    @Test
    void invalidProfileUpdateIsRejectedBeforeCallingService() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);

        mockMvc.perform(put("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " "
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerProfileService);
    }

    @Test
    void businessOwnerCannotAccessCustomerProfile() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);

        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(customerProfileService);
    }

    @Test
    void unauthenticatedRequestCannotAccessCustomerProfile() throws Exception {
        mockMvc.perform(get("/api/customer/profile"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(customerProfileService);
    }

    @Test
    void missingCustomerProfileReturnsNotFound() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);
        when(customerProfileService.getProfile("42"))
                .thenThrow(new CustomerProfileNotFoundException());

        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Customer profile not found"));
    }

    @Test
    void customerProfileReturnsForbiddenWhenDatabaseRoleNoLongerMatchesToken() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);
        when(customerProfileService.getProfile("42"))
                .thenThrow(new AccessDeniedException("Profile access denied"));

        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Profile access denied"));
    }

    @Test
    void businessOwnerCanRetrieveOwnProfileFromAuthenticatedSubject() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);
        when(businessOwnerProfileService.getProfile("42"))
                .thenReturn(businessOwnerProfile("Ada"));

        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.role").value("BUSINESS_OWNER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        verify(businessOwnerProfileService).getProfile("42");
    }

    @Test
    void businessOwnerCanUpdateProfileNameAndEmail() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);
        when(businessOwnerProfileService.updateProfile(
                        "42", new UpdateBusinessOwnerProfileRequest(
                                "Ada Lovelace", "updated@example.com")))
                .thenReturn(businessOwnerProfile("Ada Lovelace", "updated@example.com"));

        mockMvc.perform(put("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ada Lovelace",
                                  "email": "updated@example.com",
                                  "id": 99,
                                  "password": "new-password",
                                  "role": "CUSTOMER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("updated@example.com"))
                .andExpect(jsonPath("$.role").value("BUSINESS_OWNER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        verify(businessOwnerProfileService).updateProfile(
                "42", new UpdateBusinessOwnerProfileRequest(
                        "Ada Lovelace", "updated@example.com"));
    }

    @Test
    void businessOwnerCanChangePasswordThroughOwnProfileEndpoint() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);

        mockMvc.perform(put("/api/business-owner/profile/password")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "current-password",
                                  "newPassword": "new-password"
                                }
                                """))
                .andExpect(status().isNoContent());

        verify(businessOwnerProfileService).changePassword(
                "42", new ChangePasswordRequest("current-password", "new-password"));
    }

    @Test
    void invalidBusinessOwnerProfileUpdateIsRejectedBeforeCallingService() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);

        mockMvc.perform(put("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " "
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(businessOwnerProfileService);
    }

    @Test
    void customerCannotAccessBusinessOwnerProfile() throws Exception {
        whenJwtHasRole(Role.CUSTOMER);

        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(businessOwnerProfileService);
    }

    @Test
    void unauthenticatedRequestCannotAccessBusinessOwnerProfile() throws Exception {
        mockMvc.perform(get("/api/business-owner/profile"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(businessOwnerProfileService);
    }

    @Test
    void missingBusinessOwnerProfileReturnsNotFound() throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);
        when(businessOwnerProfileService.getProfile("42"))
                .thenThrow(new BusinessOwnerProfileNotFoundException());

        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Business-owner profile not found"));
    }

    @Test
    void businessOwnerProfileReturnsForbiddenWhenDatabaseRoleNoLongerMatchesToken()
            throws Exception {
        whenJwtHasRole(Role.BUSINESS_OWNER);
        when(businessOwnerProfileService.getProfile("42"))
                .thenThrow(new AccessDeniedException("Profile access denied"));

        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Profile access denied"));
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

    private CustomerProfileResponse customerProfile(String name) {
        return customerProfile(name, "ada@example.com");
    }

    private CustomerProfileResponse customerProfile(String name, String email) {
        return new CustomerProfileResponse(
                42L,
                name,
                email,
                Role.CUSTOMER,
                LocalDateTime.parse("2026-01-01T10:00:00"));
    }

    private BusinessOwnerProfileResponse businessOwnerProfile(String name) {
        return businessOwnerProfile(name, "ada@example.com");
    }

    private BusinessOwnerProfileResponse businessOwnerProfile(String name, String email) {
        return new BusinessOwnerProfileResponse(
                42L,
                name,
                email,
                Role.BUSINESS_OWNER,
                LocalDateTime.parse("2026-01-01T10:00:00"));
    }

    @Configuration
    @EnableWebMvc
    @Import({
        SecurityConfiguration.class,
        PasswordEncoderConfig.class,
        AuthController.class,
        BusinessOwnerProfileController.class,
        CustomerProfileController.class,
        AdminController.class,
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
