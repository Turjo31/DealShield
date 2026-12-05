package com.ant.dealshield.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.ant.dealshield.dto.AdminPaymentRequestResponse;
import com.ant.dealshield.dto.AdminTransactionResponse;
import com.ant.dealshield.dto.AdminUserResponse;
import com.ant.dealshield.entity.PaymentRequest;
import com.ant.dealshield.entity.Transaction;
import com.ant.dealshield.entity.User;
import com.ant.dealshield.enums.CommissionMode;
import com.ant.dealshield.enums.PaymentRequestStatus;
import com.ant.dealshield.enums.Role;
import com.ant.dealshield.repository.PaymentRequestRepository;
import com.ant.dealshield.repository.TransactionRepository;
import com.ant.dealshield.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AdminManagementServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentRequestRepository paymentRequestRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private AdminManagementService adminManagementService;

    @BeforeEach
    void setUp() {
        adminManagementService = new AdminManagementService(
                userRepository, paymentRequestRepository, transactionRepository);
    }

    @Test
    void returnsSafeUserRequestAndTransactionSummaries() {
        LocalDateTime createdAt = LocalDateTime.parse("2026-01-01T10:00:00");
        User businessOwner = user(10L, "owner@example.com", Role.BUSINESS_OWNER);
        User customer = user(20L, "customer@example.com", Role.CUSTOMER);
        User admin = user(1L, "admin@example.com", Role.ADMIN);
        PaymentRequest paymentRequest = new PaymentRequest();
        paymentRequest.setId(30L);
        paymentRequest.setBusinessOwner(businessOwner);
        paymentRequest.setCustomer(customer);
        paymentRequest.setTitle("Order");
        paymentRequest.setAmount(new BigDecimal("25.50"));
        paymentRequest.setCurrency("USD");
        paymentRequest.setCommissionMode(CommissionMode.ADD_TO_CUSTOMER);
        paymentRequest.setStatus(PaymentRequestStatus.ACCEPTED);
        paymentRequest.setCreatedAt(createdAt);
        paymentRequest.setUpdatedAt(createdAt);
        Transaction transaction = new Transaction(paymentRequest, null, "request-30");
        transaction.setSimulated(true);

        when(userRepository.findAll(any(Sort.class))).thenReturn(List.of(admin));
        when(paymentRequestRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(paymentRequest));
        when(transactionRepository.findAll(any(Sort.class))).thenReturn(List.of(transaction));

        List<AdminUserResponse> users = adminManagementService.getUsers();
        List<AdminPaymentRequestResponse> paymentRequests =
                adminManagementService.getPaymentRequests();
        List<AdminTransactionResponse> transactions =
                adminManagementService.getTransactions();

        assertEquals(Role.ADMIN, users.get(0).role());
        assertEquals("admin@example.com", users.get(0).email());
        assertEquals("owner@example.com", paymentRequests.get(0).businessOwnerEmail());
        assertEquals("customer@example.com", paymentRequests.get(0).customerEmail());
        assertEquals(new BigDecimal("25.50"), paymentRequests.get(0).amount());
        assertEquals(CommissionMode.ADD_TO_CUSTOMER, paymentRequests.get(0).commissionMode());
        assertEquals(30L, transactions.get(0).paymentRequestId());
        assertEquals("customer@example.com", transactions.get(0).customerEmail());
        assertEquals("owner@example.com", transactions.get(0).businessOwnerEmail());
        assertEquals(true, transactions.get(0).simulated());
        assertEquals(new BigDecimal("1.02"), transactions.get(0).commissionAmount());
        assertEquals(new BigDecimal("26.52"), transactions.get(0).customerChargeAmount());
        assertEquals(new BigDecimal("25.50"), transactions.get(0).ownerPayoutAmount());
        assertEquals(CommissionMode.ADD_TO_CUSTOMER, transactions.get(0).commissionMode());
    }

    @Test
    void includesUnregisteredRequestEmailWithoutCustomerDetails() {
        User businessOwner = user(10L, "owner@example.com", Role.BUSINESS_OWNER);
        PaymentRequest paymentRequest = new PaymentRequest();
        paymentRequest.setId(31L);
        paymentRequest.setBusinessOwner(businessOwner);
        paymentRequest.setRecipientEmail("future-customer@example.com");
        paymentRequest.setTitle("Order");
        paymentRequest.setAmount(new BigDecimal("25.50"));
        paymentRequest.setCurrency("USD");
        paymentRequest.setStatus(PaymentRequestStatus.PENDING);

        when(paymentRequestRepository.findAll(any(Sort.class)))
                .thenReturn(List.of(paymentRequest));

        AdminPaymentRequestResponse response =
                adminManagementService.getPaymentRequests().get(0);

        assertNull(response.customerId());
        assertNull(response.customerName());
        assertEquals("future-customer@example.com", response.customerEmail());
    }

    private User user(Long id, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setName(email.substring(0, email.indexOf('@')));
        user.setEmail(email);
        user.setRole(role);
        return user;
    }
}
