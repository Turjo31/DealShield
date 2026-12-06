package com.ant.dealshield;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ant.dealshield.dto.LoginRequest;
import com.ant.dealshield.dto.UpdateBusinessOwnerProfileRequest;
import com.ant.dealshield.dto.UpdateCustomerProfileRequest;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.TransactionRepository;
import com.ant.dealshield.repository.UserNotificationRepository;
import com.ant.dealshield.repository.UserRepository;
import java.math.BigDecimal;
import com.ant.dealshield.service.JwtValidationService;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationFlowIntegrationTest {

    private static final String REGISTRATION_ACKNOWLEDGEMENT =
            "Request processed. You can try signing in; if you already have an account, use your existing credentials.";
    private static final String TEST_JWT_SECRET = generateJwtSecret();
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentRequestRepository paymentRequestRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private UserNotificationRepository userNotificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtValidationService jwtValidationService;

    @DynamicPropertySource
    static void configureJwtKey(DynamicPropertyRegistry registry) {
        registry.add("dealshield.jwt.secret-base64", () -> TEST_JWT_SECRET);
        registry.add("dealshield.payment.gateway-mode", () -> "sandbox");
    }

    @BeforeEach
    void clearTestDatabase() {
        userNotificationRepository.deleteAll();
        transactionRepository.deleteAll();
        paymentRequestRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void customerRegistrationLoginJwtProfileAndRoleIsolationWorkEndToEnd() throws Exception {
        TestAccount account = registerAndLogin(Role.CUSTOMER);

        assertEquals(Role.CUSTOMER, jwtValidationService.extractRole(account.accessToken()));
        assertEquals(
                Long.toString(account.userId()),
                jwtValidationService.extractSubject(account.accessToken()));
        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.userId()))
                .andExpect(jsonPath("$.email").value(account.email()))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void businessOwnerRegistrationLoginJwtProfileAndRoleIsolationWorkEndToEnd()
            throws Exception {
        TestAccount account = registerAndLogin(Role.BUSINESS_OWNER);

        assertEquals(
                Role.BUSINESS_OWNER,
                jwtValidationService.extractRole(account.accessToken()));
        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.userId()))
                .andExpect(jsonPath("$.email").value(account.email()))
                .andExpect(jsonPath("$.role").value("BUSINESS_OWNER"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void customerCanUpdateProfileAndReadSavedChanges() throws Exception {
        TestAccount account = registerAndLogin(Role.CUSTOMER);
        String updatedName = "Updated Customer";
        String updatedEmail = uniqueEmail();
        String requestBody =
                JSON_MAPPER.writeValueAsString(
                        new UpdateCustomerProfileRequest(updatedName, updatedEmail));

        mockMvc.perform(put("/api/customer/profile")
                        .header("Authorization", bearer(account.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(updatedName))
                .andExpect(jsonPath("$.email").value(updatedEmail))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(updatedName))
                .andExpect(jsonPath("$.email").value(updatedEmail));
        assertEquals(200, login(updatedEmail, account.password()).getResponse().getStatus());
    }

    @Test
    void businessOwnerCanUpdateProfileAndReadSavedChanges() throws Exception {
        TestAccount account = registerAndLogin(Role.BUSINESS_OWNER);
        String updatedName = "Updated Business Owner";
        String updatedEmail = uniqueEmail();
        String requestBody =
                JSON_MAPPER.writeValueAsString(
                        new UpdateBusinessOwnerProfileRequest(updatedName, updatedEmail));

        mockMvc.perform(put("/api/business-owner/profile")
                        .header("Authorization", bearer(account.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(updatedName))
                .andExpect(jsonPath("$.email").value(updatedEmail))
                .andExpect(jsonPath("$.role").value("BUSINESS_OWNER"));

        mockMvc.perform(get("/api/business-owner/profile")
                        .header("Authorization", bearer(account.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(updatedName))
                .andExpect(jsonPath("$.email").value(updatedEmail));
        assertEquals(200, login(updatedEmail, account.password()).getResponse().getStatus());
    }

    @Test
    void customerCanChangePasswordAfterVerifyingCurrentPassword() throws Exception {
        String email = uniqueEmail();
        String currentPassword = uniquePassword();
        String newPassword = uniquePassword();
        TestAccount account = registerAndLogin(Role.CUSTOMER, email, currentPassword);

        mockMvc.perform(put("/api/customer/profile/password")
                        .header("Authorization", bearer(account.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_MAPPER.writeValueAsString(Map.of(
                                "currentPassword", currentPassword,
                                "newPassword", newPassword))))
                .andExpect(status().isNoContent());

        assertEquals(401, login(email, currentPassword).getResponse().getStatus());
        assertEquals(200, login(email, newPassword).getResponse().getStatus());
    }

    @Test
    void profileUpdateRejectsAnEmailAlreadyUsedByAnotherAccount() throws Exception {
        TestAccount customer = registerAndLogin(Role.CUSTOMER);
        TestAccount otherCustomer = registerAndLogin(Role.CUSTOMER);

        mockMvc.perform(put("/api/customer/profile")
                        .header("Authorization", bearer(customer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_MAPPER.writeValueAsString(
                                new UpdateCustomerProfileRequest(
                                        "Updated Customer", otherCustomer.email()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email address is already in use"));
    }

    @Test
    void duplicateRegistrationDoesNotOverwriteAccountOrRevealItsExistence()
            throws Exception {
        String email = uniqueEmail();
        String originalPassword = uniquePassword();

        MvcResult firstResponse = register(email, "First Name", originalPassword, Role.CUSTOMER);
        MvcResult duplicateResponse = register(
                email, "Changed Name", uniquePassword(), Role.BUSINESS_OWNER);

        assertEquals(200, firstResponse.getResponse().getStatus());
        assertEquals(200, duplicateResponse.getResponse().getStatus());
        JsonNode firstBody = JSON_MAPPER.readTree(firstResponse.getResponse().getContentAsString());
        JsonNode duplicateBody =
                JSON_MAPPER.readTree(duplicateResponse.getResponse().getContentAsString());
        assertEquals(REGISTRATION_ACKNOWLEDGEMENT, firstBody.path("message").asText());
        assertEquals(firstBody.path("message").asText(), duplicateBody.path("message").asText());
        assertFalse(duplicateResponse.getResponse().getContentAsString().contains(email));

        User persistedUser = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals("First Name", persistedUser.getName());
        assertEquals(Role.CUSTOMER, persistedUser.getRole());
        assertTrue(passwordEncoder.matches(originalPassword, persistedUser.getPassword()));
    }

    @Test
    void wrongPasswordAndUnknownEmailReturnTheSameUnauthorizedProblem() throws Exception {
        TestAccount account = registerAndLogin(Role.CUSTOMER);

        MvcResult wrongPassword = login(account.email(), uniquePassword());
        MvcResult unknownEmail = login(uniqueEmail(), uniquePassword());

        assertEquals(401, wrongPassword.getResponse().getStatus());
        assertEquals(401, unknownEmail.getResponse().getStatus());
        JsonNode wrongPasswordBody =
                JSON_MAPPER.readTree(wrongPassword.getResponse().getContentAsString());
        JsonNode unknownEmailBody =
                JSON_MAPPER.readTree(unknownEmail.getResponse().getContentAsString());
        assertEquals("Invalid email or password", wrongPasswordBody.path("detail").asText());
        assertEquals(
                wrongPasswordBody.path("detail").asText(),
                unknownEmailBody.path("detail").asText());
        assertFalse(wrongPasswordBody.has("accessToken"));
        assertFalse(unknownEmailBody.has("accessToken"));
    }

    @Test
    void missingAndInvalidTokensReturnConsistentUnauthorizedProblems() throws Exception {
        mockMvc.perform(get("/api/customer/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail")
                        .value("Authentication is required or the token is invalid or expired"));
        mockMvc.perform(get("/api/customer/profile")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail")
                        .value("Authentication is required or the token is invalid or expired"));
    }

    @Test
    void publicRegistrationRejectsAdminRole() throws Exception {
        String body = JSON_MAPPER.writeValueAsString(Map.of(
                "name", "Test User",
                "email", uniqueEmail(),
                "password", uniquePassword(),
                "role", "ADMIN"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void emailRequestRegistrationAndSimulatedEscrowLifecycleWorkEndToEnd() throws Exception {
        TestAccount owner = registerAndLogin(Role.BUSINESS_OWNER);
        String customerEmail = uniqueEmail();
        String requestBody = JSON_MAPPER.writeValueAsString(Map.of(
                "customerEmail", customerEmail,
                "title", "Website delivery",
                "description", "Landing page work",
                "amount", new BigDecimal("25.50"),
                "currency", "USD",
                "commissionMode", "DEDUCT_FROM_PAYOUT"));

        MvcResult createdRequest = mockMvc.perform(post("/api/payment-requests")
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerEmail").value(customerEmail))
                .andReturn();
        JsonNode pendingRequest =
                JSON_MAPPER.readTree(createdRequest.getResponse().getContentAsString());
        long requestId = pendingRequest.path("id").asLong();
        assertTrue(pendingRequest.path("customerId").isNull());

        TestAccount customer = registerAndLogin(Role.CUSTOMER, customerEmail);
        mockMvc.perform(post("/api/payment-requests/{requestId}/messages", requestId)
                        .header("Authorization", bearer(owner.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"Please confirm when you receive the update."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("BUSINESS_OWNER"));

        mockMvc.perform(get("/api/payment-requests/{requestId}/messages", requestId)
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].content")
                        .value("Please confirm when you receive the update."));

        mockMvc.perform(post("/api/payment-requests/{requestId}/messages", requestId)
                        .header("Authorization", bearer(customer.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"Received, thank you."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("CUSTOMER"));

        mockMvc.perform(get("/api/payment-requests/{requestId}/messages", requestId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].content").value("Received, thank you."));

        mockMvc.perform(get("/api/payment-requests/received")
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(requestId))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.notifications[0].type").value("PAYMENT_REQUEST_RECEIVED"))
                .andExpect(jsonPath("$.notifications[0].paymentRequestId").value(requestId));

        mockMvc.perform(post("/api/payment-requests/{requestId}/accept", requestId)
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.notifications[0].type").value("PAYMENT_REQUEST_ACCEPTED"))
                .andExpect(jsonPath("$.notifications[0].paymentRequestId").value(requestId));

        mockMvc.perform(post("/api/payment-requests/{requestId}/transactions", requestId)
                        .header("Authorization", bearer(customer.accessToken()))
                        .header("Idempotency-Key", "lifecycle-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "VISA",
                                  "sandboxToken": "sandbox_test_checkout"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.commissionAmount").value(1.02))
                .andExpect(jsonPath("$.customerChargeAmount").value(25.50));

        mockMvc.perform(post("/api/payment-requests/{requestId}/deliver", requestId)
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        mockMvc.perform(post("/api/payment-requests/{requestId}/release", requestId)
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RELEASED"))
                .andExpect(jsonPath("$.simulated").value(true));

        mockMvc.perform(get("/api/transactions")
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].paymentRequestId").value(requestId))
                .andExpect(jsonPath("$[0].status").value("RELEASED"))
                .andExpect(jsonPath("$[0].commissionAmount").value(1.02));
    }

    private TestAccount registerAndLogin(Role role) throws Exception {
        return registerAndLogin(role, uniqueEmail());
    }

    private TestAccount registerAndLogin(Role role, String email) throws Exception {
        return registerAndLogin(role, email, uniquePassword());
    }

    private TestAccount registerAndLogin(Role role, String email, String password)
            throws Exception {
        String submittedEmail = email.toUpperCase(Locale.ROOT);
        MvcResult registration = register(submittedEmail, "Integration User", password, role);

        assertEquals(200, registration.getResponse().getStatus());
        JsonNode registrationBody =
                JSON_MAPPER.readTree(registration.getResponse().getContentAsString());
        assertEquals(REGISTRATION_ACKNOWLEDGEMENT, registrationBody.path("message").asText());

        User persistedUser = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals(role, persistedUser.getRole());
        assertFalse(persistedUser.getPassword().equals(password));
        assertTrue(passwordEncoder.matches(password, persistedUser.getPassword()));

        MvcResult login = login(submittedEmail, password);
        assertEquals(200, login.getResponse().getStatus());
        JsonNode loginBody = JSON_MAPPER.readTree(login.getResponse().getContentAsString());
        assertEquals(persistedUser.getId(), loginBody.path("userId").asLong());
        assertEquals(email, loginBody.path("email").asText());
        assertEquals(role.name(), loginBody.path("role").asText());
        assertEquals("Bearer", loginBody.path("tokenType").asText());
        String accessToken = loginBody.path("accessToken").asText();
        assertNotNull(accessToken);
        assertFalse(accessToken.isBlank());

        return new TestAccount(email, persistedUser.getId(), accessToken, password);
    }

    private MvcResult register(String email, String name, String password, Role role)
            throws Exception {
        String body = JSON_MAPPER.writeValueAsString(Map.of(
                "name", name,
                "email", email,
                "password", password,
                "role", role.name()));
        return mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    private MvcResult login(String email, String password) throws Exception {
        String body = JSON_MAPPER.writeValueAsString(new LoginRequest(email, password));
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private static String uniqueEmail() {
        return "dealshield-e2e-" + UUID.randomUUID() + "@example.com";
    }

    private static String uniquePassword() {
        return "TestOnly-" + UUID.randomUUID() + "-Auth";
    }

    private static String generateJwtSecret() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private record TestAccount(
            String email,
            long userId,
            String accessToken,
            String password) {
    }
}
