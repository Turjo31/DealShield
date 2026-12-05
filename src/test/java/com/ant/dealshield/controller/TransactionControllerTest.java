package com.ant.dealshield.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ant.dealshield.dto.CreateTransactionRequest;
import com.ant.dealshield.dto.TransactionResponse;
import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentMethod;
import com.ant.dealshield.enums.TransactionStatus;
import com.ant.dealshield.exception.PaymentGatewayUnavailableException;
import com.ant.dealshield.service.TransactionCreationResult;
import com.ant.dealshield.service.TransactionService;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TransactionControllerTest {

    private final TransactionService transactionService = mock(TransactionService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new TransactionController(transactionService))
                .build();
    }

    @Test
    void creatingTransactionReturnsCreatedResourceAndLocation() throws Exception {
        TransactionResponse response = new TransactionResponse(
                100L,
                50L,
                new BigDecimal("25.50"),
                new BigDecimal("1.02"),
                new BigDecimal("25.50"),
                CommissionMode.DEDUCT_FROM_PAYOUT,
                "USD",
                PaymentMethod.VISA,
                "sandbox-ref-100",
                true,
                TransactionStatus.SUCCEEDED,
                null,
                null);
        when(transactionService.create(
                        "20", 50L, "retry-1",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")))
                .thenReturn(new TransactionCreationResult(response, true));

        mockMvc.perform(post("/api/payment-requests/50/transactions")
                        .header("Idempotency-Key", "retry-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentMethod":"VISA","sandboxToken":"sandbox_test_123"}
                                """)
                        .principal(new TestingAuthenticationToken("20", null)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/transactions/100"))
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
    }

    @Test
    void replayingIdempotencyKeyReturnsExistingResource() throws Exception {
        TransactionResponse response = new TransactionResponse(
                100L,
                50L,
                new BigDecimal("25.50"),
                new BigDecimal("1.02"),
                new BigDecimal("25.50"),
                CommissionMode.DEDUCT_FROM_PAYOUT,
                "USD",
                PaymentMethod.VISA,
                "sandbox-ref-100",
                true,
                TransactionStatus.SUCCEEDED,
                null,
                null);
        when(transactionService.create(
                        "20", 50L, "retry-1",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")))
                .thenReturn(new TransactionCreationResult(response, false));

        mockMvc.perform(post("/api/payment-requests/50/transactions")
                        .header("Idempotency-Key", "retry-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentMethod":"VISA","sandboxToken":"sandbox_test_123"}
                                """)
                        .principal(new TestingAuthenticationToken("20", null)))
                .andExpect(status().isOk())
                .andExpect(header().string("Location", "http://localhost/api/transactions/100"))
                .andExpect(jsonPath("$.id").value(100));
    }

    @Test
    void customerCanReadTransactionResource() throws Exception {
        TransactionResponse response = new TransactionResponse(
                100L,
                50L,
                new BigDecimal("25.50"),
                new BigDecimal("1.02"),
                new BigDecimal("25.50"),
                CommissionMode.DEDUCT_FROM_PAYOUT,
                "USD",
                PaymentMethod.VISA,
                "sandbox-ref-100",
                true,
                TransactionStatus.SUCCEEDED,
                null,
                null);
        when(transactionService.getById("20", 100L)).thenReturn(response);

        mockMvc.perform(get("/api/transactions/100")
                        .principal(new TestingAuthenticationToken("20", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.paymentRequestId").value(50));
    }

    @Test
    void rawCardFieldsAreNotAcceptedAsSandboxCredentials() throws Exception {
        mockMvc.perform(post("/api/payment-requests/50/transactions")
                        .header("Idempotency-Key", "retry-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentMethod":"VISA","cardNumber":"synthetic-only","cvv":"not-a-card"}
                                """)
                        .principal(new TestingAuthenticationToken("20", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"));
    }

    @Test
    void disabledGatewayReturnsServiceUnavailable() throws Exception {
        when(transactionService.create(
                        "20", 50L, "retry-1",
                        new CreateTransactionRequest(PaymentMethod.VISA, "sandbox_test_123")))
                .thenThrow(new PaymentGatewayUnavailableException("Sandbox mode is disabled"));

        mockMvc.perform(post("/api/payment-requests/50/transactions")
                        .header("Idempotency-Key", "retry-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paymentMethod":"VISA","sandboxToken":"sandbox_test_123"}
                                """)
                        .principal(new TestingAuthenticationToken("20", null)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Sandbox mode is disabled"));
    }
}
